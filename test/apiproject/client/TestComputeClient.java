package apiproject.client;

import apiproject.network.Delimiters;
import apiproject.network.OutputSource;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

public class TestComputeClient {

  @TempDir
  Path temporaryDirectory;

  @Test
  public void testParseCommaSeparatedInput() {

    List<Integer> values =
        ComputeClient.parseTypedInput("6, 3, 7");

    Assertions.assertEquals(
        Arrays.asList(6, 3, 7), values);
  }

  @Test
  public void testParseSpaceSeparatedInput() {

    List<Integer> values =
        ComputeClient.parseTypedInput("6  3  7");

    Assertions.assertEquals(
        Arrays.asList(6, 3, 7), values);
  }

  @Test
  public void testParseEmptyInput() {

    List<Integer> values =
        ComputeClient.parseTypedInput("   ");

    Assertions.assertTrue(values.isEmpty());
  }

  @Test
  public void testRejectInvalidIntegerInput() {

    Assertions.assertThrows(
        NumberFormatException.class,
        () -> ComputeClient.parseTypedInput("6,abc,7"));
  }

  @Test
  public void testWriteOutputWithSelectedDelimiter()
      throws Exception {

    Path outputPath =
        temporaryDirectory.resolve("results.txt");

    OutputSource output = new OutputSource(
        outputPath.toString(), new Delimiters("|"));

    List<String> results = Arrays.asList(
        "6 -> 3 -> 10 -> 5 -> 1",
        "3 -> 10 -> 5 -> 1");

    output.writeValues(results);

    String savedOutput = Files.readString(outputPath);

    Assertions.assertEquals(
        "6 -> 3 -> 10 -> 5 -> 1|3 -> 10 -> 5 -> 1",
        savedOutput);
  }
}
