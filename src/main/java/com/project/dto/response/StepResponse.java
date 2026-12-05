package com.project.dto.response;

import com.project.dto.TaskList;

public record StepResponse(TaskList.Task task, JarvisResponse response) {}

