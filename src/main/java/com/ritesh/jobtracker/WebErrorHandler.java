package com.ritesh.jobtracker;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

@ControllerAdvice(annotations = Controller.class)
public class WebErrorHandler {
    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public String rejectedIdentity(Model model) {
        model.addAttribute("message", "Please sign in with a verified Google account.");
        return "error";
    }

    @ExceptionHandler(Exception.class)
    public String unexpected(Exception exception, Model model) {
        model.addAttribute("message", "TrackIT couldn't complete that request. Please try again.");
        return "error";
    }
}
