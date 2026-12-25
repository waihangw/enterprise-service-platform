package com.waihang.esp.shared;

import org.junit.jupiter.api.Test;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ApiExceptionHandlerTest {
    @Test
    void usesFallbackMessageWhenValidationErrorHasNoDefaultMessage() {
        BindingResult bindingResult = mock(BindingResult.class);
        FieldError fieldError = new FieldError(
                "request", "email", "invalid", false, null, null, null);
        when(bindingResult.getFieldErrors()).thenReturn(List.of(fieldError));

        MethodArgumentNotValidException exception = mock(MethodArgumentNotValidException.class);
        when(exception.getBindingResult()).thenReturn(bindingResult);

        var problem = new ApiExceptionHandler().handleValidation(exception);

        assertEquals("Request validation failed", problem.getTitle());
        @SuppressWarnings("unchecked")
        List<Map<String, String>> errors =
                (List<Map<String, String>>) problem.getProperties().get("fieldErrors");
        assertEquals("email", errors.get(0).get("field"));
        assertEquals("Invalid value", errors.get(0).get("message"));
    }
}
