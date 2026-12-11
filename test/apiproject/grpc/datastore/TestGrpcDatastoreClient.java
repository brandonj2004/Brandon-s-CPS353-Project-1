package apiproject.grpc.datastore;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import apiproject.conceptual.OutputValue;
import apiproject.network.Delimiters;
import apiproject.network.InputSource;
import apiproject.network.OutputSource;
import apiproject.processes.DatastoreImpl;
import apiproject.processes.InputForCompute;
import apiproject.processes.Job;
import apiproject.processes.JobIdentifier;
import apiproject.processes.JobRequestResponse;
import apiproject.processes.SetIDResponse;
import apiproject.processes.Status;
import apiproject.processes.WriteJobResponse;

import io.grpc.Server;
import io.grpc.ServerBuilder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class TestGrpcDatastoreClient {

    @Test
    public void testClientCanBeConstructed() {
        GrpcDatastoreClient client =
            new GrpcDatastoreClient("localhost", 50052);

        client.shutdown();
    }

    @Test
    public void testCompleteDatastoreWorkflowOverGrpc() throws Exception {

        Server server = ServerBuilder.forPort(0)
            .addService(new DatastoreGrpcService(new DatastoreImpl()))
            .build()
            .start();

        GrpcDatastoreClient client =
            new GrpcDatastoreClient("localhost", server.getPort());

        Path inputFile = Files.createTempFile("grpc-input", ".txt");
        Path outputFile = Files.createTempFile("grpc-output", ".txt");

        try {
            Files.writeString(inputFile, "6,3");

            Delimiters delimiters = new Delimiters("|");

            Job job = new Job(
                new InputSource(inputFile.toString()),
                new OutputSource(outputFile.toString(), delimiters),
                delimiters
            );

            JobIdentifier jobID = client.getRecentJobID();

            Assertions.assertNotNull(jobID);
            Assertions.assertTrue(jobID.getID() > 0);

            SetIDResponse setIDResponse = client.setID(job, jobID);

            Assertions.assertNotNull(setIDResponse);

            Assertions.assertEquals(Status.INCOMPLETE, client.isComplete(job));

            WriteJobResponse writeJobResponse =
                client.writeJob(job, Status.INCOMPLETE);

            Assertions.assertNotNull(writeJobResponse);

            JobRequestResponse requestResponse =
                client.requestJob(jobID);

            Assertions.assertNotNull(requestResponse);

            Job retrievedJob = client.getJob(jobID);

            Assertions.assertNotNull(retrievedJob);
            Assertions.assertEquals(
                inputFile.toString(),
                retrievedJob.getInputSource().getFilePath()
            );

            InputForCompute input = client.extractInputFromJob(job);

            Assertions.assertNotNull(input);
            Assertions.assertEquals(Arrays.asList(6, 3), input.getValues());

            OutputValue output = new OutputValue() {
                @Override
                public List<String> getValues() {
                    return Arrays.asList("6 -> 3", "3 -> 10");
                }
            };

            WriteJobResponse outputResponse =
                client.writeOutput(job, output);

            Assertions.assertNotNull(outputResponse);

            Assertions.assertEquals(
                "6 -> 3|3 -> 10",
                Files.readString(outputFile)
            );

            WriteJobResponse completedResponse =
                client.writeJob(job, Status.COMPLETE);

            Assertions.assertNotNull(completedResponse);
            Assertions.assertEquals(Status.COMPLETE, client.isComplete(job));

        } finally {
            client.shutdown();
            server.shutdownNow();
            server.awaitTermination(5, TimeUnit.SECONDS);
            Files.deleteIfExists(inputFile);
            Files.deleteIfExists(outputFile);
        }
    }
}
