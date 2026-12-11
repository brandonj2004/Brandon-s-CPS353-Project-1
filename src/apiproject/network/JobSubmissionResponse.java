package apiproject.network;

import java.util.ArrayList;
import java.util.List;

public interface JobSubmissionResponse {

  JobResponseStatus getStatus();

  String getErrorMessage();

  boolean isSuccessful();

  default List<String> getOutputValues() {
    return new ArrayList<>();
  }
}
