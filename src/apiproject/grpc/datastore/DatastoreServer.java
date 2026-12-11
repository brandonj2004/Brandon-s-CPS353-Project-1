package apiproject.grpc.datastore;

import apiproject.processes.DatastoreImpl;

import io.grpc.Server;
import io.grpc.ServerBuilder;

import java.io.IOException;

public class DatastoreServer {

  public static final int PORT = 50052;

  public static void main(String[] args) throws IOException, InterruptedException {

    DatastoreImpl datastore = new DatastoreImpl();

    Server server = ServerBuilder
        .forPort(PORT)
        .addService(new DatastoreGrpcService(datastore))
        .build()
        .start();

    System.out.println(
        "Datastore server started on port " + PORT);

    Runtime.getRuntime().addShutdownHook(new Thread(() -> {
      System.out.println("Shutting down datastore server.");
      server.shutdown();
    }));

    server.awaitTermination();
  }
}
