package cat.itacademy.battleship_api.service;

import cat.itacademy.battleship_api.dto.StreamTicketResponse;
import cat.itacademy.battleship_api.exception.InvalidCredentialsException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class StreamTicketServiceTest {

    private static final class MutableClock extends Clock {
        private Instant current;

        MutableClock(Instant initial) {
            this.current = initial;
        }

        void advanceSeconds(long seconds) {
            this.current = this.current.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }

    @Test
    void issueAndConsumeTicket_ShouldReturnPlayerIdOnce() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-31T12:00:00Z"));
        StreamTicketService service = new StreamTicketService(clock);

        StreamTicketResponse issued = service.issueTicket("match-1", 42L);

        assertNotNull(issued.ticket());
        assertFalse(issued.ticket().isBlank());
        assertEquals(StreamTicketService.TICKET_TTL_SECONDS, issued.expiresInSeconds());
        assertEquals(42L, service.consumeTicket(issued.ticket(), "match-1"));
        assertThrows(InvalidCredentialsException.class, () -> service.consumeTicket(issued.ticket(), "match-1"));
    }

    @Test
    void consumeTicket_ShouldRejectMissingBlankAndWrongMatchId() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-31T12:00:00Z"));
        StreamTicketService service = new StreamTicketService(clock);

        assertThrows(InvalidCredentialsException.class, () -> service.consumeTicket(null, "match-1"));
        assertThrows(InvalidCredentialsException.class, () -> service.consumeTicket("   ", "match-1"));

        StreamTicketResponse issued = service.issueTicket("match-1", 7L);
        assertThrows(InvalidCredentialsException.class, () -> service.consumeTicket(issued.ticket(), "match-2"));
        assertThrows(InvalidCredentialsException.class, () -> service.consumeTicket(issued.ticket(), "match-1"));
    }

    @Test
    void consumeTicket_ShouldRejectExpiredTicket() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-31T12:00:00Z"));
        StreamTicketService service = new StreamTicketService(clock);

        StreamTicketResponse issued = service.issueTicket("match-1", 7L);
        clock.advanceSeconds(StreamTicketService.TICKET_TTL_SECONDS + 1);

        assertThrows(InvalidCredentialsException.class, () -> service.consumeTicket(issued.ticket(), "match-1"));
    }

    @Test
    void purgeExpiredTickets_ShouldRemoveExpiredEntries() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-31T12:00:00Z"));
        StreamTicketService service = new StreamTicketService(clock);

        StreamTicketResponse expired = service.issueTicket("match-1", 1L);
        clock.advanceSeconds(StreamTicketService.TICKET_TTL_SECONDS + 1);
        StreamTicketResponse valid = service.issueTicket("match-1", 2L);

        service.purgeExpiredTickets();

        assertThrows(InvalidCredentialsException.class, () -> service.consumeTicket(expired.ticket(), "match-1"));
        assertEquals(2L, service.consumeTicket(valid.ticket(), "match-1"));
    }
}
