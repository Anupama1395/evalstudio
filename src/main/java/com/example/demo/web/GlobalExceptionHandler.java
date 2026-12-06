package com.example.demo.web;

import com.example.demo.shared.EvalStudioException;
import com.example.demo.shared.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** One place for errors, instead of try/catch in every controller (refactoring R6). */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler({NotFoundException.class, NoResourceFoundException.class})
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ModelAndView notFound(Exception e) {
        return page("Not found", e.getMessage());
    }

    @ExceptionHandler({EvalStudioException.class, IllegalArgumentException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ModelAndView badRequest(RuntimeException e) {
        return page("Request could not be completed", e.getMessage());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.PAYLOAD_TOO_LARGE)
    public ModelAndView tooLarge(MaxUploadSizeExceededException e) {
        return page("File too large", "The upload limit is 10 MB.");
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ModelAndView unexpected(Exception e) {
        log.error("Unexpected error", e);
        return page("Something went wrong", e.getMessage());
    }

    private static ModelAndView page(String title, String message) {
        ModelAndView mv = new ModelAndView("error");
        mv.addObject("title", title);
        mv.addObject("message", message);
        return mv;
    }
}
