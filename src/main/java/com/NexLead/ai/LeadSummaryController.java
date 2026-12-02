package com.NexLead.ai;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/leads")
@RequiredArgsConstructor
public class LeadSummaryController {
    private final LeadSummaryService leadSummaryService;

    @PostMapping("/{id}/ai-summary")
    public ResponseEntity<LeadSummaryResponseDto> summarize(@PathVariable Long id) {
        return ResponseEntity.ok(leadSummaryService.summarize(id));
    }
}
