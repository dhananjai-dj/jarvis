package com.project.dto;

import com.project.dto.response.JarvisResponse;

public record StepResult(TaskList.Task task, JarvisResponse response) {}

