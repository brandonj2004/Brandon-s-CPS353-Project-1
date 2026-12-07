package apiproject.network;

public interface FormattedOutputResponse {

  JobResponseStatus getStatus();

  String getErrorMessage();

  boolean isSuccessful();
}
