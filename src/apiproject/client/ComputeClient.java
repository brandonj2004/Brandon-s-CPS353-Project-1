package apiproject.client;

import apiproject.grpc.compute.ComputeJobRequest;
import apiproject.grpc.compute.ComputeJobResponse;
import apiproject.grpc.compute.ComputeServiceGrpc;
import apiproject.grpc.compute.ComputeServer;
import apiproject.network.Delimiters;
import apiproject.network.InputSource;
import apiproject.network.OutputSource;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.StatusRuntimeException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class ComputeClient {

  public static void main(String[] args) {

    Scanner scanner = new Scanner(System.in);

    try {
      System.out.println("=== Collatz Computation Client ===");
      System.out.println("1. Enter integers manually");
      System.out.println("2. Read integers from a file");
      System.out.print("Choose an input option: ");

      String choice = scanner.nextLine().trim();

      List<Integer> inputValues;

      if (choice.equals("1")) {
        inputValues = readTypedInput(scanner);

      } else if (choice.equals("2")) {
        inputValues = readFileInput(scanner);

      } else {
        System.out.println("Invalid input option.");
        return;
      }

      if (inputValues.isEmpty()) {
        System.out.println("Input must contain at least one integer.");
        return;
      }

      System.out.print("Enter output file path: ");
      String outputPath = scanner.nextLine().trim();

      if (outputPath.isEmpty()) {
        System.out.println("Output file path is required.");
        return;
      }

      System.out.print(
          "Enter output delimiter (press Enter for comma): ");

      String separator = scanner.nextLine();

      if (separator.isEmpty()) {
        separator = ",";
      }

      Delimiters delimiters = new Delimiters(separator);

      ComputeJobRequest request = ComputeJobRequest.newBuilder()
          .addAllInputValues(inputValues)
          .setDelimiter(separator)
          .build();

      ManagedChannel channel = ManagedChannelBuilder
          .forAddress("localhost", ComputeServer.PORT)
          .usePlaintext()
          .build();

      try {
        ComputeServiceGrpc.ComputeServiceBlockingStub stub =
            ComputeServiceGrpc.newBlockingStub(channel);

        System.out.println("Submitting computation request...");

        ComputeJobResponse response = stub.submitJob(request);

        System.out.println("Server status: " + response.getStatus());

        if (!response.getStatus().equals("COMPLETED")) {
          System.out.println("Computation failed: "
              + response.getErrorMessage());
          return;
        }

        OutputSource output =
            new OutputSource(outputPath, delimiters);

        output.writeValues(response.getOutputValuesList());

        System.out.println("Computation completed successfully.");
        System.out.println("Results saved to: " + outputPath);

      } finally {
        channel.shutdownNow();
      }

    } catch (NumberFormatException e) {
      System.out.println(
          "Invalid input. Please enter valid integers.");

    } catch (IOException e) {
      System.out.println("Unable to read input file: "
          + e.getMessage());

    } catch (StatusRuntimeException e) {
      System.out.println("Unable to communicate with the compute server.");
      System.out.println("Details: " + e.getStatus().getDescription());

    } catch (RuntimeException e) {
      System.out.println("Client operation failed: "
          + e.getMessage());
    }
  }

  private static List<Integer> readTypedInput(Scanner scanner) {

    System.out.print(
        "Enter integers separated by commas or spaces: ");

    String line = scanner.nextLine();

    return parseTypedInput(line);
  }

  static List<Integer> parseTypedInput(String line) {

    List<Integer> values = new ArrayList<>();

    if (line == null || line.trim().isEmpty()) {
      return values;
    }

    String[] numbers = line.trim().split("[,\\s]+");

    for (String number : numbers) {
      values.add(Integer.parseInt(number));
    }

    return values;
  }

  private static List<Integer> readFileInput(Scanner scanner)
      throws IOException {

    System.out.print("Enter input file path: ");

    String filePath = scanner.nextLine().trim();

    InputSource input = new InputSource(filePath);

    return input.readValues();
  }
}
