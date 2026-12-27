package com.tomato.common;

import java.util.List;

/** The one error format used by every endpoint. */
public record ErrorResponse(Error error) {

    public record Error(String code, String message, List<FieldProblem> details) {
    }

    public record FieldProblem(String field, String message) {
    }

    public static ErrorResponse of(String code, String message) {
        return new ErrorResponse(new Error(code, message, List.of()));
    }

    public static ErrorResponse of(String code, String message, List<FieldProblem> details) {
        return new ErrorResponse(new Error(code, message, details));
    }
}
