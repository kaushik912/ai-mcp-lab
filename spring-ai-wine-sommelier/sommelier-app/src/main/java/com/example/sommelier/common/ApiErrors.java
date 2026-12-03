package com.example.sommelier.common;

import com.openai.errors.OpenAIException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class ApiErrors {

	private static final Logger log = LoggerFactory.getLogger(ApiErrors.class);

	@ExceptionHandler(OpenAIException.class)
	ProblemDetail providerFailed(OpenAIException e) {
		log.warn("Model provider call failed: {}", e.getClass().getSimpleName());
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY,
				"Model provider call failed. Check OPENROUTER_API_KEY.");
	}
}
