package threadharness;

import apiproject.network.ConfigJobResponse;
import apiproject.network.Delimiters;
import apiproject.network.InputSource;
import apiproject.network.JobSubmissionResponse;
import apiproject.network.OutputSource;
import apiproject.network.User;
import apiproject.processes.Job;

import java.io.File;

public class TestUser {

    private final User coordinator;

    public TestUser(User coordinator) {
        this.coordinator = coordinator;
    }

    public void run(String outputPath) {
        char delimiter = ';';
        String inputPath =
            "test" + File.separatorChar + "testInputFile.test";

        Delimiters delimiters =
            new Delimiters(String.valueOf(delimiter));
        InputSource input = new InputSource(inputPath);
        OutputSource output =
            new OutputSource(outputPath, delimiters);

        ConfigJobResponse response =
            coordinator.configJobRequest(input, output, delimiters);

        if (response.getResponseCode().pass()) {
            Job job =
                coordinator.configJob(input, output, delimiters);

            JobSubmissionResponse submission =
                coordinator.submitJob(job);

            if (!submission.isSuccessful()) {
                throw new RuntimeException(
                    "Job submission failed: "
                    + submission.getErrorMessage()
                );
            }
        } else {
            throw new RuntimeException("Job configuration failed.");
        }
    }
}
