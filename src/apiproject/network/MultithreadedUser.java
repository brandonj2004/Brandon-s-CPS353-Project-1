package apiproject.network;

import apiproject.conceptual.ComputeEngine;
import apiproject.conceptual.ComputationResult;
import apiproject.conceptual.OutputStatus;
import apiproject.conceptual.OutputValue;
import apiproject.processes.Datastore;
import apiproject.processes.InputForCompute;
import apiproject.processes.Job;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class MultithreadedUser implements User {

  public static final int MAX_THREADS = 4;

  private final Datastore datastore;
  private final ComputeEngine computeEngine;
  private final ExecutorService threadPool;
  private OutputSource outputSource;

  public MultithreadedUser(
      Datastore datastore, ComputeEngine computeEngine) {

    this.datastore = datastore;
    this.computeEngine = computeEngine;
    this.threadPool = Executors.newFixedThreadPool(MAX_THREADS);
  }

  @Override
  public ConfigJobResponse configJobRequest(
      InputSource in, OutputSource out, Delimiters delim) {

    if (in != null && out != null && delim != null) {
      outputSource = out;
    }

    User user = new UserImpl(datastore, computeEngine);
    return user.configJobRequest(in, out, delim);
  }

  @Override
  public Job configJob(
      InputSource in, OutputSource out, Delimiters delim) {

    User user = new UserImpl(datastore, computeEngine);
    return user.configJob(in, out, delim);
  }

  @Override
  public JobSubmissionResponse submitJob(Job job) {

    try {
      if (job == null) {
        return createResponse(
            JobResponseStatus.INVALID_INPUT, "Job is required.");
      }

      if (job.getInputSource() == null
          || job.getDelimiters() == null) {
        return createResponse(
            JobResponseStatus.INVALID_INPUT,
            "Job input and delimiters are required.");
      }

      if (datastore == null || computeEngine == null) {
        return createResponse(
            JobResponseStatus.PROCESSING_ERROR,
            "Datastore and compute engine are required.");
      }

      OutputSource destination = job.getOutputSource();

      if (destination == null) {
        destination = outputSource;
      }

      if (destination == null) {
        return createResponse(
            JobResponseStatus.INVALID_INPUT,
            "An output destination is required.");
      }

      InputForCompute input = datastore.extractInputFromJob(job);

      if (input == null) {
        return createResponse(
            JobResponseStatus.INVALID_INPUT,
            "Unable to extract computation input.");
      }

      List<Integer> values = input.getValues();

      if (values == null || values.isEmpty()) {
        return createResponse(
            JobResponseStatus.INVALID_INPUT,
            "Computation input is empty.");
      }

      List<Future<ComputationResult>> futures = new ArrayList<>();

      // Submit one ComputeEngine task for each input value.
      for (Integer value : values) {
        List<Integer> singleValue = new ArrayList<>();
        singleValue.add(value);

        InputForCompute singleInput =
            new InputForCompute(singleValue);

        futures.add(
            threadPool.submit(() -> computeEngine.solve(singleInput))
        );
      }

      List<String> combinedValues = new ArrayList<>();

      // Retrieve results in the same order as the input values.
      for (Future<ComputationResult> future : futures) {

        ComputationResult solveResponse = future.get();

        if (solveResponse == null
            || solveResponse.getStatus() == null) {
          return createResponse(
              JobResponseStatus.PROCESSING_ERROR,
              "Computation returned an invalid response.");
        }

        if (solveResponse.getStatus()
            != JobResponseStatus.COMPLETED) {
          return createResponse(
              solveResponse.getStatus(),
              "Computation failed: " + solveResponse.getStatus());
        }

        OutputValue result = solveResponse.getOutput();

        if (result == null || result.getValues() == null) {
          return createResponse(
              JobResponseStatus.PROCESSING_ERROR,
              "Computation returned invalid output.");
        }

        combinedValues.addAll(result.getValues());
      }

      OutputValue combinedOutput = new OutputValue() {
        @Override
        public List<String> getValues() {
          return new ArrayList<>(combinedValues);
        }
      };

      OutputStatus sendResponse =
          computeEngine.sendOutput(combinedOutput);

      if (sendResponse == null || sendResponse.getStatus() == null) {
        return createResponse(
            JobResponseStatus.PROCESSING_ERROR,
            "Output processing returned an invalid response.");
      }

      if (sendResponse.getStatus() != JobResponseStatus.COMPLETED) {
        return createResponse(
            sendResponse.getStatus(),
            "Unable to send computation output.");
      }

      if (job.getOutputSource() != null) {
        datastore.writeOutput(job, combinedOutput);
      } else {
        destination.writeValues(combinedOutput.getValues());
      }

      return createResponse(
          JobResponseStatus.COMPLETED, "", combinedValues);

    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();

      return createResponse(
          JobResponseStatus.PROCESSING_ERROR,
          "Job processing was interrupted.");

    } catch (ExecutionException e) {
      return createResponse(
          JobResponseStatus.PROCESSING_ERROR,
          "Job processing failed.");

    } catch (IllegalArgumentException e) {
      return createResponse(
          JobResponseStatus.INVALID_INPUT,
          getMessage(e));

    } catch (Exception e) {
      return createResponse(
          JobResponseStatus.PROCESSING_ERROR,
          getMessage(e));
    }
  }

  public List<JobSubmissionResponse> submitJobs(List<Job> jobs) {

    List<Future<JobSubmissionResponse>> futures = new ArrayList<>();
    List<JobSubmissionResponse> responses = new ArrayList<>();

    for (Job job : jobs) {
      futures.add(threadPool.submit(() -> {
        User user = new UserImpl(datastore, computeEngine);
        return user.submitJob(job);
      }));
    }

    for (Future<JobSubmissionResponse> future : futures) {
      try {
        responses.add(future.get());

      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        responses.add(createResponse(
            JobResponseStatus.PROCESSING_ERROR,
            "Job processing was interrupted."));

      } catch (ExecutionException e) {
        responses.add(createResponse(
            JobResponseStatus.PROCESSING_ERROR,
            "Job processing failed."));
      }
    }

    return responses;
  }

  @Override
  public FormattedOutputResponse loadFormattedOutput(OutputSource src) {
    User user = new UserImpl(datastore, computeEngine);
    return user.loadFormattedOutput(src);
  }

  public void shutdown() {
    threadPool.shutdown();
  }

  private String getMessage(Exception e) {
    String message = e.getMessage();

    if (message == null || message.isEmpty()) {
      return "Job submission failed.";
    }

    return message;
  }

  private JobSubmissionResponse createResponse(
      JobResponseStatus status, String message) {

    return createResponse(status, message, new ArrayList<>());
  }

  private JobSubmissionResponse createResponse(
      JobResponseStatus status,
      String message,
      List<String> outputValues) {

    List<String> savedValues = new ArrayList<>(outputValues);

    return new JobSubmissionResponse() {
      @Override
      public JobResponseStatus getStatus() {
        return status;
      }

      @Override
      public String getErrorMessage() {
        return message;
      }

      @Override
      public boolean isSuccessful() {
        return status.isSuccessful();
      }

      @Override
      public List<String> getOutputValues() {
        return new ArrayList<>(savedValues);
      }
    };
  }
}
