package com.project.dto.response;

import com.project.dto.TaskList;

public record StepResult(TaskList.Task task, JarvisResponse response) {}

