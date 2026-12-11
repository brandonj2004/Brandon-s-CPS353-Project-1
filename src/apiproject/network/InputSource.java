package apiproject.network;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

public class InputSource {

  private final String filePath;
  private final List<Integer> values;

  public InputSource() {
    this.filePath = null;
    this.values = null;
  }

  public InputSource(String filePath) {
    this.filePath = filePath;
    this.values = null;
  }

  public InputSource(List<Integer> values) {
    this.filePath = null;
    this.values = new ArrayList<>(values);
  }

  public String getFilePath() {
    return filePath;
  }

  public List<Integer> getValues() {
    if (values == null) {
      return null;
    }

    return new ArrayList<>(values);
  }

  public List<Integer> readValues() throws IOException {
    if (values != null) {
      return new ArrayList<>(values);
    }

    if (filePath == null || filePath.trim().isEmpty()) {
      throw new IOException("Input file path is required.");
    }

    List<Integer> result = new ArrayList<>();

    List<String> lines = Files.readAllLines(Paths.get(filePath));

    for (String line : lines) {
      String[] numbers = line.trim().split("[,\\s]+");

      for (String number : numbers) {
        if (!number.isEmpty()) {
          result.add(Integer.parseInt(number));
        }
      }
    }

    return result;
  }
}
