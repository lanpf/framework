package com.cloud.framework.kernel.error;

public class FrameworkException extends TechException {

    public FrameworkException(TechError error) {
        super(error);
    }

    public FrameworkException(TechError error, String message) {
        super(error, message);
    }

    public FrameworkException(TechError error, Throwable cause) {
        super(error, cause);
    }

    public FrameworkException(TechError error, String message, Throwable cause) {
        super(error, message, cause);
    }

    public static FrameworkException internalError() {
        return new FrameworkException(FrameworkError.INTERNAL_ERROR);
    }

    public static FrameworkException internalError(String message) {
        return new FrameworkException(FrameworkError.INTERNAL_ERROR, message);
    }

    public static FrameworkException internalError(String message, Throwable cause) {
        return new FrameworkException(FrameworkError.INTERNAL_ERROR, message, cause);
    }

    public static FrameworkException illegalArgument() {
        return new FrameworkException(FrameworkError.ILLEGAL_ARGUMENT);
    }

    public static FrameworkException illegalArgument(String message) {
        return new FrameworkException(FrameworkError.ILLEGAL_ARGUMENT, message);
    }

    public static FrameworkException illegalArgument(String message, Throwable cause) {
        return new FrameworkException(FrameworkError.ILLEGAL_ARGUMENT, message, cause);
    }

    public static FrameworkException illegalState() {
        return new FrameworkException(FrameworkError.ILLEGAL_STATE);
    }

    public static FrameworkException illegalState(String message) {
        return new FrameworkException(FrameworkError.ILLEGAL_STATE, message);
    }

    public static FrameworkException illegalState(String message, Throwable cause) {
        return new FrameworkException(FrameworkError.ILLEGAL_STATE, message, cause);
    }

    public static FrameworkException dependencyMissing() {
        return new FrameworkException(FrameworkError.DEPENDENCY_MISSING);
    }

    public static FrameworkException dependencyMissing(String message) {
        return new FrameworkException(FrameworkError.DEPENDENCY_MISSING, message);
    }

    public static FrameworkException dependencyMissing(String message, Throwable cause) {
        return new FrameworkException(FrameworkError.DEPENDENCY_MISSING, message, cause);
    }

    public static FrameworkException configurationInvalid() {
        return new FrameworkException(FrameworkError.CONFIGURATION_INVALID);
    }

    public static FrameworkException configurationInvalid(String message) {
        return new FrameworkException(FrameworkError.CONFIGURATION_INVALID, message);
    }

    public static FrameworkException configurationInvalid(String message, Throwable cause) {
        return new FrameworkException(FrameworkError.CONFIGURATION_INVALID, message, cause);
    }

    public static FrameworkException serializationFailed() {
        return new FrameworkException(FrameworkError.SERIALIZATION_FAILED);
    }

    public static FrameworkException serializationFailed(String message) {
        return new FrameworkException(FrameworkError.SERIALIZATION_FAILED, message);
    }

    public static FrameworkException serializationFailed(String message, Throwable cause) {
        return new FrameworkException(FrameworkError.SERIALIZATION_FAILED, message, cause);
    }

    public static FrameworkException deserializationFailed() {
        return new FrameworkException(FrameworkError.DESERIALIZATION_FAILED);
    }

    public static FrameworkException deserializationFailed(String message) {
        return new FrameworkException(FrameworkError.DESERIALIZATION_FAILED, message);
    }

    public static FrameworkException deserializationFailed(String message, Throwable cause) {
        return new FrameworkException(FrameworkError.DESERIALIZATION_FAILED, message, cause);
    }
}
