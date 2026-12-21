package com.selassies.table.web;

import com.selassies.table.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.handler.AbstractHandlerExceptionResolver;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;

// The last resort for a failure nobody planned for: logs it with its stack trace and answers a 500
// in the usual ApiError shape, without exposing the exception's message.
//
// A resolver with the lowest precedence rather than @ExceptionHandler(Exception.class): Spring's own
// resolvers run first, so 404, 405, 415 and the original routes' 400 for an unreadable body keep their
// existing responses. Only an exception that all of them decline reaches this one.
@Component
public class UnexpectedErrorResolver extends AbstractHandlerExceptionResolver {

    private static final Logger log = LoggerFactory.getLogger(UnexpectedErrorResolver.class);

    private final JsonMapper json;

    public UnexpectedErrorResolver(JsonMapper json) {
        this.json = json;
        setOrder(Ordered.LOWEST_PRECEDENCE);
    }

    @Override
    protected ModelAndView doResolveException(HttpServletRequest request, HttpServletResponse response,
                                              Object handler, Exception ex) {
        log.error("Unexpected error handling {} {}", request.getMethod(), request.getRequestURI(), ex);
        HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;
        ApiError body = new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), ErrorCode.INTERNAL_ERROR,
                "Something went wrong on our side. Please try again later", Map.of());
        try {
            response.setStatus(status.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            json.writeValue(response.getOutputStream(), body);
        } catch (IOException | RuntimeException writeFailed) {
            log.error("Could not write the error response", writeFailed);
        }
        return new ModelAndView();
    }
}
