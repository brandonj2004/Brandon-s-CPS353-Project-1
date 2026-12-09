package apiproject.network;

import apiproject.conceptual.ComputeEngine;
import apiproject.processes.Datastore;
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

  public MultithreadedUser(
      Datastore datastore, ComputeEngine computeEngine) {

    this.datastore = datastore;
    this.computeEngine = computeEngine;
    this.threadPool = Executors.newFixedThreadPool(MAX_THREADS);
  }

  @Override
  public ConfigJobResponse configJobRequest(
      InputSource in, OutputSource out, Delimiters delim) {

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
      Future<JobSubmissionResponse> result =
          threadPool.submit(() -> {
            User user = new UserImpl(datastore, computeEngine);
            return user.submitJob(job);
          });

      return result.get();

    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return createErrorResponse(
          JobResponseStatus.PROCESSING_ERROR,
          "Job processing was interrupted.");

    } catch (ExecutionException e) {
      return createErrorResponse(
          JobResponseStatus.PROCESSING_ERROR,
          "Job processing failed.");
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
        responses.add(createErrorResponse(
            JobResponseStatus.PROCESSING_ERROR,
            "Job processing was interrupted."));

      } catch (ExecutionException e) {
        responses.add(createErrorResponse(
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

  private JobSubmissionResponse createErrorResponse(
      JobResponseStatus status, String message) {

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
    };
  }
}
