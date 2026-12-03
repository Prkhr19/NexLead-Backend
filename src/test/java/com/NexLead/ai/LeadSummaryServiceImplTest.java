package com.NexLead.ai;

import com.NexLead.common.exception.ResourceNotFoundException;
import com.NexLead.lead.dto.LeadActivityPageResponseDto;
import com.NexLead.lead.dto.LeadNotePageResponseDto;
import com.NexLead.lead.dto.LeadResponseDto;
import com.NexLead.lead.service.LeadActivityService;
import com.NexLead.lead.service.LeadNoteService;
import com.NexLead.lead.service.LeadService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith (MockitoExtension.class)
class LeadSummaryServiceImplTest {
    @Mock private LeadService leadService;
    @Mock private LeadActivityService leadActivityService;
    @Mock private LeadNoteService leadNoteService;
    @Mock private LlmClient llmClient;
    @InjectMocks private LeadSummaryServiceImpl service;

    @Test
    void summarize_throwsAndSkipsLlm_whenLeadNotFound(){
        when(leadService.getLeadById(99L)).thenThrow(new ResourceNotFoundException("Lead not found with id: 99"));

        assertThrows(ResourceNotFoundException.class, () -> service.summarize(99L));

        verify(llmClient, never()).generate(any());
    }

    @Test
    void summarize_returnLlmSummary_whenLeadExists(){
        LeadResponseDto lead = LeadResponseDto.builder().id(5L).city("Bhopal").build();
        when(leadService.getLeadById(5L)).thenReturn(lead);
        when(leadNoteService.getNotesByLeadId(eq(5L), any(Pageable.class))).thenReturn(LeadNotePageResponseDto.builder().content(List.of()).build());
        when(leadActivityService.getTimeline(eq(5L), any(Pageable.class))).thenReturn(LeadActivityPageResponseDto.builder().content(List.of()).build());
        when(llmClient.generate(anyString())).thenReturn("test summary");
        LeadSummaryResponseDto response = service.summarize(5L);

        assertEquals(5L, response.getLeadId());
        assertEquals("test summary", response.getSummary());
    }

    @Test
    void summarize_excludesPhoneAndEmailFromPrompt(){
        LeadResponseDto responseDto = LeadResponseDto.builder().id(5L).email("secret@example.com").city("Bhopal").phone("1234567890").build();
        when(leadService.getLeadById(5L)).thenReturn(responseDto);
        when(leadNoteService.getNotesByLeadId(eq(5L), any(Pageable.class))).thenReturn(LeadNotePageResponseDto.builder().content(List.of()).build());
        when(leadActivityService.getTimeline(eq(5L), any(Pageable.class))).thenReturn(LeadActivityPageResponseDto.builder().content(List.of()).build());
        when(llmClient.generate(anyString())).thenReturn("ok");

        service.summarize(5L);

        ArgumentCaptor<String>captor = ArgumentCaptor.forClass(String.class);
        verify(llmClient).generate(captor.capture());
        String prompt = captor.getValue();

        assertTrue(prompt.contains("Bhopal"));
        assertFalse(prompt.contains("1234567890"));
        assertFalse(prompt.contains("secret@example.com"));
    }

}