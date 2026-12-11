package apiproject.grpc.compute;

import apiproject.conceptual.ComputeEngine;
import apiproject.conceptual.ComputeEngineImpl;
import apiproject.grpc.datastore.GrpcDatastoreClient;
import apiproject.network.Delimiters;
import apiproject.network.InputSource;
import apiproject.network.JobResponseStatus;
import apiproject.network.JobSubmissionResponse;
import apiproject.network.MultithreadedUser;
import apiproject.network.OutputSource;
import apiproject.processes.Job;

import io.grpc.stub.StreamObserver;

public class ComputeGrpcService
    extends ComputeServiceGrpc.ComputeServiceImplBase {

  private final GrpcDatastoreClient datastore;
  private final ComputeEngine computeEngine;

  public ComputeGrpcService(GrpcDatastoreClient datastore) {
    this.datastore = datastore;
    this.computeEngine = new ComputeEngineImpl();
  }

  @Override
  public void submitJob(
      ComputeJobRequest request,
      StreamObserver<ComputeJobResponse> responseObserver) {

    MultithreadedUser coordinator =
        new MultithreadedUser(datastore, computeEngine);

    try {
      if (request.getInputValuesList().isEmpty()) {
        responseObserver.onNext(
            createResponse(
                JobResponseStatus.INVALID_INPUT,
                "At least one input value is required."));
        responseObserver.onCompleted();
        return;
      }

      String separator = request.getDelimiter();

      if (separator == null || separator.isEmpty()) {
        separator = ",";
      }

      InputSource input =
          new InputSource(request.getInputValuesList());

      OutputSource output = new OutputSource();

      Delimiters delimiters = new Delimiters(separator);

      coordinator.configJobRequest(input, output, delimiters);

      Job job = new Job(input, null, delimiters);

      JobSubmissionResponse result = coordinator.submitJob(job);

      if (result == null) {
        responseObserver.onNext(
            createResponse(
                JobResponseStatus.PROCESSING_ERROR,
                "The coordinator returned no response."));
      } else {
        ComputeJobResponse.Builder response =
            ComputeJobResponse.newBuilder()
                .setStatus(result.getStatus().name())
                .setErrorMessage(result.getErrorMessage());

        response.addAllOutputValues(result.getOutputValues());

        responseObserver.onNext(response.build());
      }

      responseObserver.onCompleted();

    } catch (Exception e) {
      responseObserver.onNext(
          createResponse(
              JobResponseStatus.PROCESSING_ERROR,
              getMessage(e)));
      responseObserver.onCompleted();

    } finally {
      coordinator.shutdown();
    }
  }

  private ComputeJobResponse createResponse(
      JobResponseStatus status, String message) {

    return ComputeJobResponse.newBuilder()
        .setStatus(status.name())
        .setErrorMessage(message)
        .build();
  }

  private String getMessage(Exception e) {
    String message = e.getMessage();

    if (message == null || message.isEmpty()) {
      return "Compute server could not process the job.";
    }

    return message;
  }
}
