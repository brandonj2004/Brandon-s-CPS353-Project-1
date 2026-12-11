package apiproject.grpc.compute;

import apiproject.grpc.datastore.GrpcDatastoreClient;

import io.grpc.Server;
import io.grpc.ServerBuilder;

import java.io.IOException;

public class ComputeServer {

  public static final int PORT = 50051;
  public static final String DATASTORE_HOST = "localhost";
  public static final int DATASTORE_PORT = 50052;

  public static void main(String[] args)
      throws IOException, InterruptedException {

    GrpcDatastoreClient datastore =
        new GrpcDatastoreClient(DATASTORE_HOST, DATASTORE_PORT);

    Server server = ServerBuilder
        .forPort(PORT)
        .addService(new ComputeGrpcService(datastore))
        .build()
        .start();

    System.out.println(
        "Compute server started on port " + PORT);

    Runtime.getRuntime().addShutdownHook(new Thread(() -> {
      System.out.println("Shutting down compute server.");
      server.shutdown();
      datastore.shutdown();
    }));

    server.awaitTermination();
  }
}
