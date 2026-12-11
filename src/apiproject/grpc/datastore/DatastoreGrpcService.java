package apiproject.grpc.datastore;

import apiproject.conceptual.OutputValue;
import apiproject.network.Delimiters;
import apiproject.network.InputSource;
import apiproject.network.OutputSource;
import apiproject.processes.DatastoreImpl;
import apiproject.processes.InputForCompute;
import apiproject.processes.Job;
import apiproject.processes.JobIdentifier;
import apiproject.processes.Status;

import io.grpc.stub.StreamObserver;

import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;
import java.util.List;
import java.util.Map;

public class DatastoreGrpcService
    extends DatastoreServiceGrpc.DatastoreServiceImplBase {

  private final DatastoreImpl datastore;
  private final Map<Integer, Job> jobs = new ConcurrentHashMap<>();

  public DatastoreGrpcService(DatastoreImpl datastore) {
    this.datastore = datastore;
  }

  private synchronized Job getOrCreateJob(JobData data) {

    if (data == null || data.getJobId() <= 0) {
      return null;
    }

    Job job = jobs.get(data.getJobId());

    if (job != null) {
      return job;
    }

    InputSource inputSource = null;
    OutputSource outputSource = null;
    Delimiters delimiters = null;

    if (data.getHasInputValues()) {
      inputSource = new InputSource(data.getInputValuesList());
    } else if (data.getHasInputSource()) {
      inputSource = new InputSource(data.getInputFilePath());
    }

    if (data.getHasDelimiters()) {
      delimiters = new Delimiters(data.getDelimiter());
    }

    if (data.getHasOutputSource()) {
      outputSource = new OutputSource(
          data.getOutputFilePath(),
          delimiters == null ? new Delimiters() : delimiters);
    }

    job = new Job(inputSource, outputSource, delimiters);
    jobs.put(data.getJobId(), job);

    return job;
  }

  private JobData toJobData(Job job, int jobID) {

    JobData.Builder data = JobData.newBuilder()
        .setJobId(jobID);

    if (job.getInputSource() != null) {
      data.setHasInputSource(true);

      if (job.getInputSource().getValues() != null) {
        data.setHasInputValues(true);
        data.addAllInputValues(job.getInputSource().getValues());
      } else {
        data.setInputFilePath(job.getInputSource().getFilePath());
      }
    }

    if (job.getOutputSource() != null) {
      data.setHasOutputSource(true);
      data.setOutputFilePath(job.getOutputSource().getFilePath());
    }

    if (job.getDelimiters() != null) {
      data.setHasDelimiters(true);
      data.setDelimiter(job.getDelimiters().getSeparator());
    }

    return data.build();
  }

  @Override
  public void getRecentJobID(
      EmptyRequest request,
      StreamObserver<JobIDResponse> observer) {

    try {
      JobIdentifier id = datastore.getRecentJobID();

      observer.onNext(
          JobIDResponse.newBuilder()
              .setJobId(id.getID())
              .build());

      observer.onCompleted();

    } catch (RuntimeException e) {
      observer.onError(
          io.grpc.Status.INTERNAL
              .withDescription("Unable to generate job ID.")
              .asRuntimeException());
    }
  }

  @Override
  public void setID(
      SetIDRequest request,
      StreamObserver<OperationResponse> observer) {

    OperationResponse.Builder response =
        OperationResponse.newBuilder();

    try {
      JobData data = request.getJob();
      Job job = getOrCreateJob(data);

      if (job == null || request.getJobId() <= 0) {
        response.setSuccess(false);
        response.setErrorMessage("Invalid job or job ID.");
      } else if (datastore.setID(
          job, new JobIdentifier(request.getJobId())) == null) {
        response.setSuccess(false);
        response.setErrorMessage("Unable to assign job ID.");
      } else {
        response.setSuccess(true);
      }

      observer.onNext(response.build());
      observer.onCompleted();

    } catch (RuntimeException e) {
      observer.onError(
          io.grpc.Status.INTERNAL
              .withDescription("Unable to assign job ID.")
              .asRuntimeException());
    }
  }

  @Override
  public void isComplete(
      JobRequest request,
      StreamObserver<StatusResponse> observer) {

    try {
      Job job = jobs.get(request.getJobId());

      Status status = datastore.isComplete(job);

      observer.onNext(
          StatusResponse.newBuilder()
              .setComplete(status.complete())
              .build());

      observer.onCompleted();

    } catch (RuntimeException e) {
      observer.onError(
          io.grpc.Status.INTERNAL
              .withDescription("Unable to check job status.")
              .asRuntimeException());
    }
  }

  @Override
  public void writeJob(
      WriteJobRequest request,
      StreamObserver<OperationResponse> observer) {

    OperationResponse.Builder response =
        OperationResponse.newBuilder();

    try {
      Job job = getOrCreateJob(request.getJob());

      Status status = request.getComplete()
          ? Status.COMPLETE : Status.INCOMPLETE;

      if (job == null
          || datastore.writeJob(job, status) == null) {
        response.setSuccess(false);
        response.setErrorMessage("Unable to store job.");
      } else {
        response.setSuccess(true);
      }

      observer.onNext(response.build());
      observer.onCompleted();

    } catch (RuntimeException e) {
      observer.onError(
          io.grpc.Status.INTERNAL
              .withDescription("Unable to store job.")
              .asRuntimeException());
    }
  }

  @Override
  public void requestJob(
      JobRequest request,
      StreamObserver<OperationResponse> observer) {

    OperationResponse.Builder response =
        OperationResponse.newBuilder();

    try {
      if (datastore.requestJob(
          new JobIdentifier(request.getJobId())) == null) {
        response.setSuccess(false);
        response.setErrorMessage("Job was not found.");
      } else {
        response.setSuccess(true);
      }

      observer.onNext(response.build());
      observer.onCompleted();

    } catch (RuntimeException e) {
      observer.onError(
          io.grpc.Status.INTERNAL
              .withDescription("Unable to request job.")
              .asRuntimeException());
    }
  }

  @Override
  public void getJob(
      JobRequest request,
      StreamObserver<JobResponse> observer) {

    try {
      Job job = datastore.getJob(
          new JobIdentifier(request.getJobId()));

      JobResponse.Builder response =
          JobResponse.newBuilder();

      if (job != null) {
        response.setFound(true);
        response.setJob(toJobData(job, request.getJobId()));
      } else {
        response.setFound(false);
      }

      observer.onNext(response.build());
      observer.onCompleted();

    } catch (RuntimeException e) {
      observer.onError(
          io.grpc.Status.INTERNAL
              .withDescription("Unable to retrieve job.")
              .asRuntimeException());
    }
  }

  @Override
  public void extractInputFromJob(
      JobData request,
      StreamObserver<InputResponse> observer) {

    InputResponse.Builder response =
        InputResponse.newBuilder();

    try {
      Job job = getOrCreateJob(request);

      InputForCompute input =
          job == null ? null : datastore.extractInputFromJob(job);

      if (input == null) {
        response.setSuccess(false);
        response.setErrorMessage(
            "Unable to read the input source.");
      } else {
        response.setSuccess(true);
        response.addAllValues(input.getValues());
      }

      observer.onNext(response.build());
      observer.onCompleted();

    } catch (RuntimeException e) {
      observer.onError(
          io.grpc.Status.INTERNAL
              .withDescription("Input extraction failed.")
              .asRuntimeException());
    }
  }

  @Override
  public void writeOutput(
      WriteOutputRequest request,
      StreamObserver<OperationResponse> observer) {

    OperationResponse.Builder response =
        OperationResponse.newBuilder();

    try {
      Job job = getOrCreateJob(request.getJob());

      List<String> values =
          new ArrayList<>(request.getValuesList());

      OutputValue output = new OutputValue() {
        @Override
        public List<String> getValues() {
          return new ArrayList<>(values);
        }
      };

      if (job == null
          || datastore.writeOutput(job, output) == null) {
        response.setSuccess(false);
        response.setErrorMessage(
            "Unable to write output file.");
      } else {
        response.setSuccess(true);
      }

      observer.onNext(response.build());
      observer.onCompleted();

    } catch (RuntimeException e) {
      observer.onError(
          io.grpc.Status.INTERNAL
              .withDescription("Output writing failed.")
              .asRuntimeException());
    }
  }
}
