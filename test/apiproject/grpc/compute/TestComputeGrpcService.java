package apiproject.grpc.compute;

import apiproject.grpc.datastore.DatastoreGrpcService;
import apiproject.grpc.datastore.GrpcDatastoreClient;
import apiproject.processes.DatastoreImpl;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Server;
import io.grpc.ServerBuilder;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.concurrent.TimeUnit;

public class TestComputeGrpcService {

  @Test
  public void testComputeJobOverGrpc() throws Exception {

    Server datastoreServer = ServerBuilder.forPort(0)
        .addService(new DatastoreGrpcService(new DatastoreImpl()))
        .build()
        .start();

    GrpcDatastoreClient datastoreClient =
        new GrpcDatastoreClient(
            "localhost", datastoreServer.getPort());

    Server computeServer = ServerBuilder.forPort(0)
        .addService(new ComputeGrpcService(datastoreClient))
        .build()
        .start();

    ManagedChannel channel = ManagedChannelBuilder
        .forAddress("localhost", computeServer.getPort())
        .usePlaintext()
        .build();

    try {
      ComputeServiceGrpc.ComputeServiceBlockingStub stub =
          ComputeServiceGrpc.newBlockingStub(channel);

      ComputeJobRequest request = ComputeJobRequest.newBuilder()
          .addAllInputValues(Arrays.asList(6, 3, 7))
          .setDelimiter("|")
          .build();

      ComputeJobResponse response = stub.submitJob(request);

      Assertions.assertEquals("COMPLETED", response.getStatus(), response.getErrorMessage());
      Assertions.assertEquals("", response.getErrorMessage());

      Assertions.assertEquals(
          Arrays.asList(
              "6 -> 3 -> 10 -> 5 -> 16 -> 8 -> 4 -> 2 -> 1",
              "3 -> 10 -> 5 -> 16 -> 8 -> 4 -> 2 -> 1",
              "7 -> 22 -> 11 -> 34 -> 17 -> 52 -> 26 -> 13 -> 40 -> 20 -> 10 -> 5 -> 16 -> 8 -> 4 -> 2 -> 1"
          ),
          response.getOutputValuesList()
      );

      ComputeJobRequest invalidRequest =
          ComputeJobRequest.newBuilder().build();

      ComputeJobResponse invalidResponse =
          stub.submitJob(invalidRequest);

      Assertions.assertEquals(
          "INVALID_INPUT", invalidResponse.getStatus());

      Assertions.assertTrue(
          invalidResponse.getErrorMessage().contains(
              "At least one input value"));

      Assertions.assertTrue(
          invalidResponse.getOutputValuesList().isEmpty());

    } finally {
      channel.shutdownNow();
      channel.awaitTermination(5, TimeUnit.SECONDS);

      computeServer.shutdownNow();
      computeServer.awaitTermination(5, TimeUnit.SECONDS);

      datastoreClient.shutdown();

      datastoreServer.shutdownNow();
      datastoreServer.awaitTermination(5, TimeUnit.SECONDS);
    }
  }
}
