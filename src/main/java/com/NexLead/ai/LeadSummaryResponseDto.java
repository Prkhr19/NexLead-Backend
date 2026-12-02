package com.NexLead.ai;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class LeadSummaryResponseDto {
    private Long leadId;
    private String summary;
}
