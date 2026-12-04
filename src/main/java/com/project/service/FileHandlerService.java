package com.project.service;

import com.project.dto.requests.FileActionRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

@Service
public class FileHandlerService {

    private static final Logger logger = LoggerFactory.getLogger(FileHandlerService.class);
    private static final String ALLOWED_ROOT_DIRECTORY = "/Users/dhananjai_dj/Documents/jarvis/jarvis_playground/";
    private static final Path ROOT_FOLDER = Path.of(ALLOWED_ROOT_DIRECTORY);

    private final ObjectMapper objectMapper;

    public FileHandlerService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String SearchFile(String toolInput) {
        List<Path> results;
        try {
            FileActionRequest fileActionRequest = objectMapper.convertValue(toolInput, FileActionRequest.class);
            try (Stream<Path> entries = Files.list(Path.of(ALLOWED_ROOT_DIRECTORY + fileActionRequest.folderName()))) {
                results = entries.filter(Files::isRegularFile)
                        .filter(file -> file.getFileName().toString().contains(fileActionRequest.searchKey()))
                        .map(Path::toAbsolutePath).toList();
            }
        } catch (Exception e) {
            logger.error("Error in file search {}", e.getMessage());
            results = List.of();
        }
        return objectMapper.writeValueAsString(Map.of("results", results));

    }

    public String SearchFolder(String toolInput) {
        List<Path> results;
        try {
            FileActionRequest fileActionRequest = objectMapper.convertValue(toolInput, FileActionRequest.class);
            try (Stream<Path> entries = Files.list(Path.of(ALLOWED_ROOT_DIRECTORY + fileActionRequest.folderName()))) {
                results = entries.filter(Files::isDirectory)
                        .filter(file -> file.getFileName().toString().contains(fileActionRequest.searchKey()))
                        .map(Path::toAbsolutePath).toList();
            }

        } catch (Exception e) {
            logger.error("Error in folder search {}", e.getMessage());
            results = List.of();
        }
        return objectMapper.writeValueAsString(Map.of("results", results));
    }

    public String findFilesContaining(String toolInput) {
        List<Path> results;
        try {
            FileActionRequest fileActionRequest = objectMapper.convertValue(toolInput, FileActionRequest.class);
            try (Stream<Path> stream = Files.find(
                    Path.of(ALLOWED_ROOT_DIRECTORY + fileActionRequest.folderName()),
                    Integer.MAX_VALUE,
                    (path, attrs) -> attrs.isRegularFile()
                            && path.getFileName().toString().contains(fileActionRequest.searchKey()))) {
                results = stream.map(Path::toAbsolutePath).toList();
            }
        } catch (Exception e) {
            logger.error("Error in findingFile {}", e.getMessage());
            results = List.of();
        }
        return objectMapper.writeValueAsString(Map.of("results", results));
    }

    public String writeFile(String toolInput) {
        boolean isSuccess = false;
        String message = "Unable to write the content to the file right now";
        try {
            FileActionRequest fileActionRequest = objectMapper.convertValue(toolInput, FileActionRequest.class);
            Path path = Path.of(ALLOWED_ROOT_DIRECTORY + fileActionRequest.path());
            Files.writeString(path, fileActionRequest.content(), StandardCharsets.UTF_8);
            isSuccess = true;
            message = "Content has been written to the file path which you has given";
        } catch (Exception e) {
            logger.error("Error in writing file {}", e.getMessage());
            message += e.getMessage();
        }
        return objectMapper.writeValueAsString(Map.of("status", isSuccess, "message", message));
    }

    public String readFile(String toolInput) {
        boolean isSuccess = false;
        String message = "Unable to read the content of the file right now";
        String content = "";
        try {
            FileActionRequest fileActionRequest = objectMapper.convertValue(toolInput, FileActionRequest.class);
            Path path = Path.of(ALLOWED_ROOT_DIRECTORY + fileActionRequest.path());
            content = Files.readString(path);
        } catch (Exception e) {
            logger.error("Error in reading file {}", e.getMessage());
            message += e.getMessage();
        }
        return objectMapper.writeValueAsString(Map.of("status", isSuccess, "message", message, "content", content));
    }

    public String createFolder(String toolInput) {
        boolean isSuccess = false;
        String message = "Unable to create the folder right now";
        try {
            FileActionRequest fileActionRequest = objectMapper.convertValue(toolInput, FileActionRequest.class);
            Path path = Path.of(ALLOWED_ROOT_DIRECTORY + fileActionRequest.path() + fileActionRequest.folderName());
            Files.createDirectories(path);
            isSuccess = true;
            message = "Folder has been created successfully";
        } catch (Exception e) {
            logger.error("Error in creating folder {}", e.getMessage());
            message += e.getMessage();
        }
        return objectMapper.writeValueAsString(Map.of("status", isSuccess, "message", message));
    }
}
