package apiproject.grpc.datastore;

import apiproject.conceptual.OutputValue;
import apiproject.network.Delimiters;
import apiproject.network.InputSource;
import apiproject.network.OutputSource;
import apiproject.processes.Datastore;
import apiproject.processes.InputForCompute;
import apiproject.processes.Job;
import apiproject.processes.JobIdentifier;
import apiproject.processes.JobRequestResponse;
import apiproject.processes.SetIDResponse;
import apiproject.processes.Status;
import apiproject.processes.WriteJobResponse;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.StatusRuntimeException;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;

public class GrpcDatastoreClient implements Datastore {

  private final ManagedChannel channel;
  private final DatastoreServiceGrpc.DatastoreServiceBlockingStub stub;
  private final Map<Job, Integer> jobIDs = new IdentityHashMap<>();

  public GrpcDatastoreClient(String host, int port) {

    channel = ManagedChannelBuilder
        .forAddress(host, port)
        .usePlaintext()
        .build();

    stub = DatastoreServiceGrpc.newBlockingStub(channel);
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

  private int getJobID(Job job) {

    Integer id = jobIDs.get(job);

    if (id == null) {
      JobIDResponse response = stub.getRecentJobID(
          EmptyRequest.newBuilder().build());

      id = response.getJobId();
      jobIDs.put(job, id);

      OperationResponse result = stub.setID(
          SetIDRequest.newBuilder()
              .setJob(toJobData(job, id))
              .setJobId(id)
              .build());

      if (!result.getSuccess()) {
        jobIDs.remove(job);
        return 0;
      }
    }

    return id;
  }

  @Override
  public synchronized JobIdentifier getRecentJobID() {

    try {
      JobIDResponse response = stub.getRecentJobID(
          EmptyRequest.newBuilder().build());

      return new JobIdentifier(response.getJobId());

    } catch (StatusRuntimeException e) {
      return null;
    }
  }

  @Override
  public synchronized SetIDResponse setID(
      Job job, JobIdentifier jobId) {

    if (job == null || jobId == null || jobId.getID() <= 0) {
      return null;
    }

    try {
      OperationResponse response = stub.setID(
          SetIDRequest.newBuilder()
              .setJob(toJobData(job, jobId.getID()))
              .setJobId(jobId.getID())
              .build());

      if (!response.getSuccess()) {
        return null;
      }

      jobIDs.put(job, jobId.getID());

      return new SetIDResponse() {
      };

    } catch (StatusRuntimeException e) {
      return null;
    }
  }

  @Override
  public synchronized Status isComplete(Job job) {

    if (job == null) {
      return Status.INCOMPLETE;
    }

    Integer id = jobIDs.get(job);

    if (id == null) {
      return Status.INCOMPLETE;
    }

    try {
      StatusResponse response = stub.isComplete(
          JobRequest.newBuilder().setJobId(id).build());

      return response.getComplete()
          ? Status.COMPLETE : Status.INCOMPLETE;

    } catch (StatusRuntimeException e) {
      return Status.INCOMPLETE;
    }
  }

  @Override
  public synchronized WriteJobResponse writeJob(
      Job job, Status status) {

    if (job == null || status == null) {
      return null;
    }

    Integer id = jobIDs.get(job);

    if (id == null) {
      return null;
    }

    try {
      OperationResponse response = stub.writeJob(
          WriteJobRequest.newBuilder()
              .setJob(toJobData(job, id))
              .setComplete(status.complete())
              .build());

      if (!response.getSuccess()) {
        return null;
      }

      return new WriteJobResponse() {
      };

    } catch (StatusRuntimeException e) {
      return null;
    }
  }

  @Override
  public synchronized JobRequestResponse requestJob(
      JobIdentifier jobId) {

    if (jobId == null || jobId.getID() <= 0) {
      return null;
    }

    try {
      OperationResponse response = stub.requestJob(
          JobRequest.newBuilder()
              .setJobId(jobId.getID())
              .build());

      if (!response.getSuccess()) {
        return null;
      }

      return new JobRequestResponse() {
      };

    } catch (StatusRuntimeException e) {
      return null;
    }
  }

  @Override
  public synchronized Job getJob(JobIdentifier jobId) {

    if (jobId == null || jobId.getID() <= 0) {
      return null;
    }

    try {
      JobResponse response = stub.getJob(
          JobRequest.newBuilder()
              .setJobId(jobId.getID())
              .build());

      if (!response.getFound()) {
        return null;
      }

      JobData data = response.getJob();

      InputSource input = null;

      if (data.getHasInputValues()) {
        input = new InputSource(data.getInputValuesList());
      } else if (data.getHasInputSource()) {
        input = new InputSource(data.getInputFilePath());
      }

      Delimiters delimiters = data.getHasDelimiters()
          ? new Delimiters(data.getDelimiter()) : null;

      OutputSource output = data.getHasOutputSource()
          ? new OutputSource(
              data.getOutputFilePath(),
              delimiters == null ? new Delimiters() : delimiters)
          : null;

      Job job = new Job(input, output, delimiters);
      jobIDs.put(job, jobId.getID());

      return job;

    } catch (StatusRuntimeException e) {
      return null;
    }
  }

  @Override
  public synchronized InputForCompute extractInputFromJob(Job job) {

    if (job == null || job.getInputSource() == null) {
      return null;
    }

    boolean hasValues = job.getInputSource().getValues() != null;
    boolean hasFilePath = job.getInputSource().getFilePath() != null
        && !job.getInputSource().getFilePath().trim().isEmpty();

    if (!hasValues && !hasFilePath) {
      return null;
    }

    try {
      int id = getJobID(job);

      if (id <= 0) {
        return null;
      }

      InputResponse response = stub.extractInputFromJob(
          toJobData(job, id));

      if (!response.getSuccess()) {
        return null;
      }

      return new InputForCompute(
          new ArrayList<>(response.getValuesList()));

    } catch (StatusRuntimeException e) {
      return null;
    }
  }

  @Override
  public synchronized WriteJobResponse writeOutput(
      Job job, OutputValue output) {

    if (job == null || job.getOutputSource() == null
        || job.getOutputSource().getFilePath() == null
        || job.getOutputSource().getFilePath().trim().isEmpty()
        || output == null || output.getValues() == null
        || output.getValues().isEmpty()) {
      return null;
    }

    try {
      int id = getJobID(job);

      if (id <= 0) {
        return null;
      }

      OperationResponse response = stub.writeOutput(
          WriteOutputRequest.newBuilder()
              .setJob(toJobData(job, id))
              .addAllValues(output.getValues())
              .build());

      if (!response.getSuccess()) {
        return null;
      }

      return new WriteJobResponse() {
      };

    } catch (StatusRuntimeException e) {
      return null;
    }
  }

  public void shutdown() {
    channel.shutdown();
  }
}
