package com.banking.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorDetail(String code, int status, String path, Map<String, String> fieldErrors) {
}
