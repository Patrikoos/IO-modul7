package pl.eduevent.catalog.controller;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import pl.eduevent.catalog.model.CatalogQuery;
import pl.eduevent.catalog.model.EventFilter;
import pl.eduevent.catalog.model.FilterType;
import pl.eduevent.catalog.model.SortOrder;
import pl.eduevent.catalog.service.CatalogService;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CatalogControllerTest {

    private static final String EVENTS_URL = "/api/catalog/events";

    private final CatalogService catalogService = mock(CatalogService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new CatalogController(catalogService))
                .build();
    }

    @Test
    void searchBindsRequestParametersToCatalogQuery() throws Exception {
        CatalogQuery expectedQuery = new CatalogQuery(
                "Java",
                new EventFilter(FilterType.AVAILABILITY, "FULL"),
                SortOrder.DATE_ASC
        );
        when(catalogService.search(expectedQuery)).thenReturn(List.of());

        mockMvc.perform(get(EVENTS_URL)
                        .param("keyword", "Java")
                        .param("filter.type", "AVAILABILITY")
                        .param("filter.value", "FULL")
                        .param("sortOrder", "DATE_ASC"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(catalogService).search(expectedQuery);
    }

    @Test
    void searchReturnsBadRequestWhenServiceRejectsFilter() throws Exception {
        CatalogQuery invalidQuery = new CatalogQuery(
                null, new EventFilter(FilterType.DATE, "abc"), null
        );
        when(catalogService.search(invalidQuery))
                .thenThrow(new IllegalArgumentException("Niepoprawna data"));

        mockMvc.perform(get(EVENTS_URL)
                        .param("filter.type", "DATE")
                        .param("filter.value", "abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void detailsReturnNotFoundForUnknownEvent() throws Exception {
        UUID eventId = UUID.randomUUID();
        when(catalogService.getEventDetails(eventId)).thenReturn(null);

        mockMvc.perform(get(EVENTS_URL + "/{eventId}", eventId))
                .andExpect(status().isNotFound());
    }
}