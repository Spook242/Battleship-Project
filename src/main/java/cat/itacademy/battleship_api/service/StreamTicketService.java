package cat.itacademy.battleship_api.service;

import cat.itacademy.battleship_api.dto.StreamTicketResponse;
import cat.itacademy.battleship_api.exception.InvalidCredentialsException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class StreamTicketService {

    public static final long TICKET_TTL_SECONDS = 30L;

    private final Clock clock;
    private final ConcurrentHashMap<String, TicketEntry> tickets = new ConcurrentHashMap<>();

    private record TicketEntry(String matchId, Long playerId, Instant expiresAt) {
    }

    @Autowired
    public StreamTicketService() {
        this(Clock.systemUTC());
    }

    StreamTicketService(Clock clock) {
        this.clock = clock;
    }

    public StreamTicketResponse issueTicket(String matchId, Long playerId) {
        String ticket = UUID.randomUUID().toString();
        Instant expiresAt = clock.instant().plusSeconds(TICKET_TTL_SECONDS);
        tickets.put(ticket, new TicketEntry(matchId, playerId, expiresAt));
        return new StreamTicketResponse(ticket, TICKET_TTL_SECONDS);
    }

    public Long consumeTicket(String ticket, String matchId) {
        if (ticket == null || ticket.isBlank()) {
            throw new InvalidCredentialsException("Missing stream ticket");
        }
        TicketEntry entry = tickets.remove(ticket);
        if (entry == null || clock.instant().isAfter(entry.expiresAt()) || !entry.matchId().equals(matchId)) {
            throw new InvalidCredentialsException("Invalid or expired stream ticket");
        }
        return entry.playerId();
    }

    @Scheduled(fixedRate = 60_000)
    public void purgeExpiredTickets() {
        Instant now = clock.instant();
        tickets.entrySet().removeIf(e -> now.isAfter(e.getValue().expiresAt()));
    }
}
