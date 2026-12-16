package com.example.demo.unit;

import com.example.demo.controller.BookMyShowController;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;

class BookMyShowControllerUnitTest {

    private final BookMyShowController controller = new BookMyShowController(new ObjectMapper());

    @Test
    void rejectsSubstringFalsePositivesAndComingSoonEntries() {
        String sampleJson = """
                {
                  "moviesData": {
                    "BookMyShow": {
                      "arrEvents": [
                        {
                          "EventTitle": "Nandini Returns",
                          "EventCode": "ET00999999",
                          "EventIsComingSoon": "N"
                        },
                        {
                          "EventTitle": "Upcoming Epic",
                          "EventCode": "ET00888888",
                          "EventIsComingSoon": "Y"
                        },
                        {
                          "EventTitle": "Pushpa 2: The Rule",
                          "EventCode": "ET00356773",
                          "EventIsComingSoon": "N"
                        }
                      ]
                    }
                  }
                }
                """;

        // "dini" must NOT false-match inside "Nandini Returns"
        assertFalse(BookMyShowController.titleMatchesStrict("Nandini Returns", "dini"));
        var diniRes = invokeFind(sampleJson, "dini");
        assertFalse(diniRes.matched());

        // "Upcoming Epic" marked IsComingSoon=Y must NOT be flagged available
        var upcomingRes = invokeFind(sampleJson, "Upcoming Epic");
        assertTrue(upcomingRes.matched());
        assertTrue(upcomingRes.comingSoon());

        // Exact title match "Pushpa 2" -> matches "Pushpa 2: The Rule" with resolved ET URL
        var pushpaRes = invokeFind(sampleJson, "Pushpa 2");
        assertTrue(pushpaRes.matched());
        assertFalse(pushpaRes.comingSoon());
        assertEquals("https://in.bookmyshow.com/mumbai/movies/pushpa-2-the-rule/ET00356773", pushpaRes.resolvedUrl());
    }

    private BookMyShowController.MatchResult invokeFind(String json, String title) {
        return controller.findMovieInQuickbookJson(json, title, "mumbai");
    }
}
