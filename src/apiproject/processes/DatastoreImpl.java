package apiproject.processes;

import apiproject.conceptual.OutputValue;
import apiproject.network.Delimiters;
import apiproject.network.OutputSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

public class DatastoreImpl implements Datastore {

  private final Map<Integer, Job> jobs = new HashMap<>();
  private final Map<Integer, Status> jobStatuses = new HashMap<>();
  private final Map<Job, Integer> assignedJobIDs = new IdentityHashMap<>();
  private int nextJobID = 1;
  private int recentJobID = 0;

  @Override
  public synchronized JobIdentifier getRecentJobID() {
    // No parameters are supplied, so there is nothing to validate.
    recentJobID = nextJobID++;
    return new JobIdentifier(recentJobID);
  }

  @Override
  public synchronized SetIDResponse setID(Job job, JobIdentifier jobId) {
    if (job == null || jobId == null || jobId.getID() <= 0) {
      return null;
    }

    try {
      assignedJobIDs.put(job, jobId.getID());

      return new SetIDResponse() {
      };
    } catch (RuntimeException e) {
      return null;
    }
  }

  @Override
  public synchronized Status isComplete(Job job) {
    if (job == null) {
      return Status.INCOMPLETE;
    }

    try {
      Integer jobID = assignedJobIDs.get(job);

      if (jobID == null) {
        return Status.INCOMPLETE;
      }

      return jobStatuses.getOrDefault(jobID, Status.INCOMPLETE);
    } catch (RuntimeException e) {
      return Status.INCOMPLETE;
    }
  }

  @Override
  public synchronized WriteJobResponse writeJob(Job job, Status status) {
    if (job == null || status == null) {
      return null;
    }

    try {
      Integer jobID = assignedJobIDs.get(job);

      if (jobID == null) {
        return null;
      }

      jobs.put(jobID, job);
      jobStatuses.put(jobID, status);

      return new WriteJobResponse() {
      };
    } catch (RuntimeException e) {
      return null;
    }
  }

  @Override
  public synchronized JobRequestResponse requestJob(JobIdentifier jobId) {
    if (jobId == null || jobId.getID() <= 0) {
      return null;
    }

    try {
      if (!jobs.containsKey(jobId.getID())) {
        return null;
      }

      return new JobRequestResponse() {
      };
    } catch (RuntimeException e) {
      return null;
    }
  }

  @Override
  public synchronized Job getJob(JobIdentifier jobId) {
    if (jobId == null || jobId.getID() <= 0) {
      return null;
    }

    try {
      return jobs.get(jobId.getID());
    } catch (RuntimeException e) {
      return null;
    }
  }

  @Override
  public InputForCompute extractInputFromJob(Job job) {
    if (job == null || job.getInputSource() == null
        || job.getInputSource().getFilePath() == null
        || job.getInputSource().getFilePath().trim().isEmpty()) {
      return null;
    }

    try {
      return new InputForCompute(job.getInputSource().readValues());
    } catch (IOException | RuntimeException e) {
      return null;
    }
  }

  @Override
  public WriteJobResponse writeOutput(Job job, OutputValue output) {
    if (job == null || job.getOutputSource() == null
        || job.getOutputSource().getFilePath() == null
        || job.getOutputSource().getFilePath().trim().isEmpty()) {
      return null;
    }

    if (output == null || output.getValues() == null) {
      return null;
    }

    try {
      OutputSource destination = job.getOutputSource();
      Delimiters delimiters = destination.getDelimiters();

      String separator = ",";

      if (job.getDelimiters() != null) {
        separator = job.getDelimiters().getSeparator();
      } else if (delimiters != null) {
        separator = delimiters.getSeparator();
      }

      if (separator == null) {
        return null;
      }

      String formattedOutput =
          String.join(separator, output.getValues());

      Files.write(
          Paths.get(destination.getFilePath()),
          formattedOutput.getBytes(StandardCharsets.UTF_8));

      return new WriteJobResponse() {
      };

    } catch (IOException | RuntimeException e) {
      return null;
    }
  }
}
