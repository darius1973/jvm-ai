package jvm.ai.project.controller;

import jvm.ai.project.experiment.ExperimentType;
import jvm.ai.project.service.ExperimentService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/experiments")
@RequiredArgsConstructor
public class ExperimentController {

    private final ExperimentService experimentService;

    @PostMapping("/{type}/start")
    public void start(@PathVariable ExperimentType type) {
        experimentService.start(type);
    }

    @PostMapping("/{type}/stop")
    public void stop(@PathVariable ExperimentType type) {
        experimentService.stop(type);
    }
}

