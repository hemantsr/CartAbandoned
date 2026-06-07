package com.example.cartabandoned.campaign;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class CampaignOrchestrationController {
    private final CampaignOrchestrationService service;

    public CampaignOrchestrationController(CampaignOrchestrationService service) {
        this.service = service;
    }

    @PostMapping("/campaign-configs")
    public CampaignDtos.CampaignConfigResponse createConfig(@Valid @RequestBody CampaignDtos.CreateCampaignConfigRequest request) {
        return service.toResponse(service.createConfig(request));
    }

    @GetMapping("/campaign-configs")
    public List<CampaignDtos.CampaignConfigResponse> listConfigs() {
        return service.listConfigs().stream().map(service::toResponse).toList();
    }

    @GetMapping("/campaign-configs/{id}")
    public CampaignDtos.CampaignConfigResponse getConfig(@PathVariable String id) {
        return service.toResponse(service.getConfig(id));
    }

    @GetMapping("/campaign-configs/active")
    public CampaignDtos.CampaignConfigResponse getActiveConfig(@RequestParam CampaignType campaignType) {
        return service.toResponse(service.getActiveConfig(campaignType));
    }

    @GetMapping("/campaign/enrollments")
    public List<CampaignDtos.EnrollmentResponse> listEnrollments(
            @RequestParam(required = false) SubjectType subjectType,
            @RequestParam(required = false) String subjectId
    ) {
        return service.listEnrollments(subjectType, subjectId).stream().map(service::toResponse).toList();
    }

    @GetMapping("/campaign/enrollments/{id}")
    public CampaignDtos.EnrollmentResponse getEnrollment(@PathVariable String id) {
        return service.toResponse(service.getEnrollment(id));
    }

    @PostMapping("/campaign/enrollments/{id}/cancel")
    public CampaignDtos.EnrollmentResponse cancelEnrollment(
            @PathVariable String id,
            @RequestBody(required = false) CampaignDtos.CancelEnrollmentRequest request
    ) {
        String reason = request == null || request.reason() == null ? "MANUAL_CANCEL" : request.reason();
        return service.toResponse(service.cancelEnrollment(id, reason));
    }

    @GetMapping("/campaign/milestone-executions")
    public List<CampaignDtos.MilestoneExecutionResponse> listExecutions(@RequestParam(required = false) String enrollmentId) {
        return service.listExecutions(enrollmentId).stream().map(service::toResponse).toList();
    }

    @PostMapping("/campaign/callbacks/milestone-due")
    public void milestoneDue(@Valid @RequestBody CampaignDtos.MilestoneDueCallbackRequest request) {
        service.handleMilestoneDue(request.enrollmentId(), request.milestoneId());
    }
}
