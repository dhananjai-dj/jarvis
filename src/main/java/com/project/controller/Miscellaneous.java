package com.project.controller;

import com.project.service.AiService;
import com.project.util.Synthesizer;
import com.project.util.ToolProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.util.*;

@RestController
@RequestMapping("/misc")
public class Miscellaneous {


    @Autowired
    Synthesizer synthesizer;
    @Autowired
    AiService aiService;
    @Autowired
    ToolCallbackProvider provider;
    @Autowired
    ToolProvider toolFilter;

    @GetMapping("/speak")
    public void speak() throws Exception {
        File wav = synthesizer.synthesizes("On it Sir!", "waiting_message.wav");
        synthesizer.speak(wav);
    }

    @GetMapping("/tool")
    public String tool(@RequestParam String query) {
        Set<String> wanted = Set.of("playMusic", "searchSpotify");
        List<ToolCallback> list = Arrays.stream(provider.getToolCallbacks())
                .filter(tc -> wanted.contains(tc.getToolDefinition().name()))
                .toList();
        return aiService.performToolCalling(query, list, "ci").finalText();
    }

    @GetMapping("/list/tool")
    public Map<String, ?> toolsList() {
        return toolFilter.getTools();
    }


}
