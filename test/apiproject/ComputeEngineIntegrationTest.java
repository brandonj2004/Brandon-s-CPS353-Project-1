package apiproject;

import apiproject.conceptual.ComputeEngineImpl;
import apiproject.network.Delimiters;
import apiproject.network.InMemoryInputSource;
import apiproject.network.InMemoryOutputSource;
import apiproject.network.InputSource;
import apiproject.network.OutputSource;
import apiproject.network.JobResponseStatus;
import apiproject.network.JobSubmissionResponse;
import apiproject.network.UserImpl;
import apiproject.processes.DatastoreImpl;
import apiproject.processes.InMemoryDatastore;
import apiproject.processes.Job;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

public class ComputeEngineIntegrationTest {

  @Test
  public void testComputeEngineWithInMemoryDataStore() {
    InMemoryInputSource input =
        new InMemoryInputSource(Arrays.asList(1, 10, 25));

    InMemoryOutputSource output = new InMemoryOutputSource();

    ComputeEngineImpl computeEngine = new ComputeEngineImpl();

    InMemoryDatastore datastore =
        new InMemoryDatastore(input, output);

    UserImpl user = new UserImpl(datastore, computeEngine);
    Delimiters delimiters = new Delimiters(",");

    user.configJobRequest(input, output, delimiters);

    Job job = new Job(input, output, delimiters);
    JobSubmissionResponse response = user.submitJob(job);

    assertEquals(JobResponseStatus.COMPLETED, response.getStatus());

    List<String> expectedOutput = Arrays.asList(
        "1",
        "10 -> 5 -> 16 -> 8 -> 4 -> 2 -> 1",
        "25 -> 76 -> 38 -> 19 -> 58 -> 29 -> 88 -> 44 -> 22 -> 11 -> 34 -> 17 -> 52 -> 26 -> 13 -> 40 -> 20 -> 10 -> 5 -> 16 -> 8 -> 4 -> 2 -> 1"
    );

    assertEquals(expectedOutput, output.outputValues);
  }

  @Test
  public void testMissingInputFileReturnsFileAccessError(
      @TempDir Path tempDir) {

    String missingInputPath =
        tempDir.resolve("missing-input.txt").toString();

    String outputPath =
        tempDir.resolve("output.txt").toString();

    DatastoreImpl datastore = new DatastoreImpl();
    ComputeEngineImpl computeEngine = new ComputeEngineImpl();
    UserImpl user = new UserImpl(datastore, computeEngine);

    Job job = new Job(
        new InputSource(missingInputPath),
        new OutputSource(outputPath),
        new Delimiters(","));

    JobSubmissionResponse response = user.submitJob(job);

    assertNotNull(response);
    assertEquals(
        JobResponseStatus.FILE_ACCESS_ERROR,
        response.getStatus());
  }
}
