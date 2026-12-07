package jvm.ai.project.controller;


import jvm.ai.project.scheduler.JvmMetricsScheduler;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
@RequestMapping("/training")
public class TrainingController {

    private final JvmMetricsScheduler scheduler;

    @PostMapping("/complete")
    public void completeTraining() {
        try {
            scheduler.finishTraining();
        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    exception.getMessage()
            );
        }
    }
}
