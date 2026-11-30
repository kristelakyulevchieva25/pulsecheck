package com.pulsecheck;

import com.pulsecheck.controller.IncidentController;
import com.pulsecheck.exception.GlobalExceptionHandler;
import com.pulsecheck.exception.IncidentNotFoundException;
import com.pulsecheck.exception.InvalidIncidentTransitionException;
import com.pulsecheck.service.IncidentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class IncidentControllerTests {

    private MockMvc mockMvc;
    private IncidentService incidentService;

    @BeforeEach
    void setUp() {
        incidentService = Mockito.mock(IncidentService.class);
        IncidentController controller = new IncidentController(incidentService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    void listReturns400WhenSortFieldIsInvalid() throws Exception {
        mockMvc.perform(get("/api/v1/incidents?sort=foo"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void acknowledgeReturns404WhenIncidentNotFound() throws Exception {
        Long id = 1L;
        Mockito.when(incidentService.acknowledge(id))
                .thenThrow(new IncidentNotFoundException(id));

        mockMvc.perform(post("/api/v1/incidents/{id}/acknowledge", id))
                .andExpect(status().isNotFound());
    }

    @Test
    void acknowledgeReturns409WhenTransitionIsInvalid() throws Exception {
        Long id = 1L;
        Mockito.when(incidentService.acknowledge(id))
                .thenThrow(new InvalidIncidentTransitionException("Cannot acknowledge RESOLVED incident"));

        mockMvc.perform(post("/api/v1/incidents/{id}/acknowledge", id))
                .andExpect(status().isConflict());
    }

    @Test
    void resolveReturns404WhenIncidentNotFound() throws Exception {
        Long id = 1L;
        Mockito.when(incidentService.resolve(id))
                .thenThrow(new IncidentNotFoundException(id));

        mockMvc.perform(post("/api/v1/incidents/{id}/resolve", id))
                .andExpect(status().isNotFound());
    }

    @Test
    void resolveReturns409WhenTransitionIsInvalid() throws Exception {
        Long id = 1L;
        Mockito.when(incidentService.resolve(id))
                .thenThrow(new InvalidIncidentTransitionException("Incident is already RESOLVED"));

        mockMvc.perform(post("/api/v1/incidents/{id}/resolve", id))
                .andExpect(status().isConflict());
    }


}