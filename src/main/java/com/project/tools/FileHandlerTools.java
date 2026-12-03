package com.project.tools;

import com.project.dto.requests.FileActionRequest;
import com.project.service.FileHandlerService;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

@Component
public class FileHandlerTools {
    @Bean
    ToolCallback getToolForFileSearch(FileHandlerService fileHandlerService) {
        ToolDefinition toolDefinition = ToolDefinition.builder()
                .name("SearchFile")
                .description("Search for regular files matching a search key inside a single target folder")
                .inputSchema(FileActionRequest.getSchema())
                .build();
        return new InternalTools(toolDefinition, fileHandlerService::SearchFile);
    }

    @Bean
    ToolCallback getToolForFolderSearch(FileHandlerService fileHandlerService) {
        ToolDefinition toolDefinition = ToolDefinition.builder()
                .name("SearchFolder")
                .description("Search for subfolders matching a search key inside a single target folder")
                .inputSchema(FileActionRequest.getSchema())
                .build();
        return new InternalTools(toolDefinition, fileHandlerService::SearchFolder);
    }

    @Bean
    ToolCallback getToolForRecursiveFileSearch(FileHandlerService fileHandlerService) {
        ToolDefinition toolDefinition = ToolDefinition.builder()
                .name("FindFilesContaining")
                .description("Recursively search a starting folder and all subfolders for files containing a name")
                .inputSchema(FileActionRequest.getSchema())
                .build();
        return new InternalTools(toolDefinition, fileHandlerService::findFilesContaining);
    }

    @Bean
    ToolCallback getToolForCreating(FileHandlerService fileHandlerService) {
        ToolDefinition toolDefinition = ToolDefinition.builder()
                .name("FileCreator")
                .description("To create a folder in a particular path")
                .inputSchema(FileActionRequest.getSchema())
                .build();
        return new InternalTools(toolDefinition, fileHandlerService::createFolder);
    }

    @Bean
    ToolCallback getToolForReading(FileHandlerService fileHandlerService) {
        ToolDefinition toolDefinition = ToolDefinition.builder()
                .name("FileReader")
                .description("To read a file from a particular path")
                .inputSchema(FileActionRequest.getSchema())
                .build();
        return new InternalTools(toolDefinition, fileHandlerService::readFile);
    }

    @Bean
    ToolCallback getToolForWriting(FileHandlerService fileHandlerService) {
        ToolDefinition toolDefinition = ToolDefinition.builder()
                .name("FileWriter")
                .description("To write any kind on data in the particular file by passing the path")
                .inputSchema(FileActionRequest.getSchema())
                .build();
        return new InternalTools(toolDefinition, fileHandlerService::writeFile);
    }

}

