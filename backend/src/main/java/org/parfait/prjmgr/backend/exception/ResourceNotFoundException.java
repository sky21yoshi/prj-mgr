package org.parfait.prjmgr.backend.exception;

/** 指定されたリソースが見つからない場合に送出される例外。 */
public class ResourceNotFoundException extends RuntimeException {

  public ResourceNotFoundException(String message) {
    super(message);
  }
}
