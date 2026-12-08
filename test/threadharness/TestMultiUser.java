package threadharness;

import apiproject.network.User;
import apiproject.network.UserImpl;
import apiproject.network.MultithreadedUser;
import apiproject.conceptual.ComputeEngine;
import apiproject.conceptual.ComputeEngineImpl;
import apiproject.conceptual.ComputationResult;
import apiproject.conceptual.OutputStatus;
import apiproject.conceptual.OutputValue;
import apiproject.processes.Datastore;
import apiproject.processes.DatastoreImpl;
import apiproject.processes.InputForCompute;
import apiproject.processes.Job;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class TestMultiUser {

    @Test
    public void compareMultiAndSingleThreaded() throws Exception {
        int nThreads = 4;

        User singleCoordinator = new UserImpl(
            new DatastoreImpl(),
            new ComputeEngineImpl()
        );

        CountDownLatch allJobsStarted =
            new CountDownLatch(nThreads);

        CountDownLatch releaseJobs =
            new CountDownLatch(1);

        ComputeEngine pausedComputeEngine =
            new PausedComputeEngine(allJobsStarted, releaseJobs);

        MultithreadedUser multiCoordinator =
            new MultithreadedUser(
                new DatastoreImpl(),
                pausedComputeEngine
            );

        List<TestUser> singleUsers = new ArrayList<>();
        List<TestUser> multiUsers = new ArrayList<>();

        for (int i = 0; i < nThreads; i++) {
            singleUsers.add(new TestUser(singleCoordinator));
            multiUsers.add(new TestUser(multiCoordinator));
        }

        String singleThreadFilePrefix =
            "testMultiUser.compareMultiAndSingleThreaded.test.singleThreadOut.tmp";

        String multiThreadFilePrefix =
            "testMultiUser.compareMultiAndSingleThreaded.test.multiThreadOut.tmp";

        ExecutorService clientPool =
            Executors.newFixedThreadPool(nThreads);

        try {
            for (int i = 0; i < nThreads; i++) {
                File singleOutput =
                    new File(singleThreadFilePrefix + i);
                singleOutput.deleteOnExit();

                singleUsers.get(i).run(
                    singleOutput.getCanonicalPath()
                );
            }

            List<File> multiOutputFiles = new ArrayList<>();
            List<Future<?>> results = new ArrayList<>();

            for (int i = 0; i < nThreads; i++) {
                File multiOutput =
                    new File(multiThreadFilePrefix + i);
                multiOutput.deleteOnExit();
                multiOutputFiles.add(multiOutput);

                String outputPath =
                    multiOutput.getCanonicalPath();

                TestUser testUser = multiUsers.get(i);

                results.add(
                    clientPool.submit(
                        () -> testUser.run(outputPath)
                    )
                );
            }

            boolean started = allJobsStarted.await(
                5, TimeUnit.SECONDS
            );

            Assertions.assertTrue(
                started,
                "All jobs should reach computation concurrently."
            );

            for (File output : multiOutputFiles) {
                Assertions.assertFalse(
                    output.exists(),
                    "Output file should not exist before computation finishes."
                );
            }

            releaseJobs.countDown();

            for (Future<?> future : results) {
                future.get();
            }

            List<String> singleThreaded =
                loadAllOutput(singleThreadFilePrefix, nThreads);

            List<String> multiThreaded =
                loadAllOutput(multiThreadFilePrefix, nThreads);

            Assertions.assertEquals(
                singleThreaded,
                multiThreaded
            );

        } finally {
            releaseJobs.countDown();
            clientPool.shutdown();
            multiCoordinator.shutdown();
        }
    }

    private List<String> loadAllOutput(
        String prefix, int nThreads
    ) throws IOException {
        List<String> result = new ArrayList<>();

        for (int i = 0; i < nThreads; i++) {
            File output = new File(prefix + i);

            result.addAll(
                Files.readAllLines(output.toPath())
            );
        }

        return result;
    }

    private static class PausedComputeEngine
        implements ComputeEngine {

        private final ComputeEngineImpl delegate =
            new ComputeEngineImpl();

        private final CountDownLatch allJobsStarted;
        private final CountDownLatch releaseJobs;

        PausedComputeEngine(
            CountDownLatch allJobsStarted,
            CountDownLatch releaseJobs
        ) {
            this.allJobsStarted = allJobsStarted;
            this.releaseJobs = releaseJobs;
        }

        @Override
        public ComputationResult solve(InputForCompute input) {
            allJobsStarted.countDown();

            try {
                if (!releaseJobs.await(5, TimeUnit.SECONDS)) {
                    throw new RuntimeException(
                        "Timed out waiting to release computation."
                    );
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException(e);
            }

            return delegate.solve(input);
        }

        @Override
        public OutputStatus sendOutput(OutputValue value) {
            return delegate.sendOutput(value);
        }
    }
}
