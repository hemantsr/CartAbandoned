package com.example.cartabandoned.detector;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/detector")
public class AbandonedCartDetectorController {
    private final AbandonedCartDetectorService detectorService;

    public AbandonedCartDetectorController(AbandonedCartDetectorService detectorService) {
        this.detectorService = detectorService;
    }

    @GetMapping("/abandonment-checks")
    public List<DetectorDtos.AbandonmentCheckScheduleResponse> listChecks() {
        return detectorService.listChecks().stream().map(detectorService::toResponse).toList();
    }

    @GetMapping("/mappings")
    public List<DetectorDtos.CartRecoveryMappingResponse> listMappings() {
        return detectorService.listMappings().stream().map(detectorService::toResponse).toList();
    }

    @PostMapping("/callbacks/abandonment-check")
    public void abandonmentCheck(@Valid @RequestBody DetectorDtos.AbandonmentCheckCallbackRequest request) {
        detectorService.handleAbandonmentCheck(request.cartId(), request.expectedLastUpdatedAt());
    }
}
