package apiproject.network;

import apiproject.conceptual.ComputeEngine;
import apiproject.conceptual.ComputationResult;
import apiproject.conceptual.OutputStatus;
import apiproject.conceptual.OutputValue;
import apiproject.processes.Datastore;
import apiproject.processes.InputForCompute;
import apiproject.processes.Job;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.times;

public class TestUser {

  @Test
  public void testUserCanBeCreated() {
    Datastore datastore = mock(Datastore.class);
    ComputeEngine computeEngine = mock(ComputeEngine.class);
    MultithreadedUser user = new MultithreadedUser(datastore, computeEngine);
    assertNotNull(user);
    user.shutdown();
  }

  @Test
  public void testSubmitJobCoordinatesDatastoreAndComputeEngine() {
    Datastore datastore = mock(Datastore.class);
    ComputeEngine computeEngine = mock(ComputeEngine.class);
    MultithreadedUser user = new MultithreadedUser(datastore, computeEngine);
    Job job = new Job(
        new InputSource("input.txt"),
        new OutputSource("output.txt"),
        new Delimiters(","));
    InputForCompute input =
        new InputForCompute(Arrays.asList(1, 2, 3));
    OutputValue output = mock(OutputValue.class);

    ComputationResult solveResponse = mock(ComputationResult.class);
    when(solveResponse.getStatus()).thenReturn(JobResponseStatus.COMPLETED);
    when(solveResponse.getOutput()).thenReturn(output);
    when(output.getValues()).thenReturn(Arrays.asList("1"));

    OutputStatus sendResponse = mock(OutputStatus.class);
    when(sendResponse.getStatus()).thenReturn(JobResponseStatus.COMPLETED);

    when(datastore.extractInputFromJob(job)).thenReturn(input);
    when(computeEngine.solve(any(InputForCompute.class)))
        .thenReturn(solveResponse);
    when(computeEngine.sendOutput(any(OutputValue.class)))
        .thenReturn(sendResponse);

    user.submitJob(job);

    verify(datastore).extractInputFromJob(job);
    verify(computeEngine, times(3)).solve(any(InputForCompute.class));
    verify(computeEngine).sendOutput(any(OutputValue.class));
    verify(datastore).writeOutput(eq(job), any(OutputValue.class));
    user.shutdown();
  }

  @Test
  public void testConfigJobRequestBlocksMissingInput() {
    MultithreadedUser user = new MultithreadedUser(null, null);
    ConfigJobResponse response =
        user.configJobRequest(null, new OutputSource(), null);

    assertEquals(
        ConfigJobResponseCode.Blocked,
        response.getResponseCode());
    user.shutdown();
  }
}
