package cat.itacademy.battleship_api.service;

import cat.itacademy.battleship_api.dto.MatchEvent;
import cat.itacademy.battleship_api.dto.MatchResponse;
import cat.itacademy.battleship_api.model.Board;
import cat.itacademy.battleship_api.model.Match;
import cat.itacademy.battleship_api.model.Ship;
import cat.itacademy.battleship_api.model.enums.MatchStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SseMatchEventPublisherTest {

    private Deque<SseEmitter> emitterQueue;
    private SseMatchEventPublisher publisher;

    @BeforeEach
    void setUp() {
        emitterQueue = new ArrayDeque<>();
        publisher = new SseMatchEventPublisher() {
            @Override
            protected SseEmitter createEmitter() {
                return emitterQueue.removeFirst();
            }
        };
    }

    private Match sampleMatch() {
        return Match.builder()
                .id("match-1")
                .roomCode("K7P9QM")
                .status(MatchStatus.PLAYING)
                .player1Id(1L)
                .player1Username("Alice")
                .player1Board(Board.builder()
                        .ships(List.of(Ship.builder().type("DESTROYER").size(2).cells(List.of("A1", "A2")).sunk(false).build()))
                        .build())
                .player2Id(2L)
                .player2Username("Bob")
                .player2Board(Board.builder()
                        .ships(List.of(Ship.builder().type("DESTROYER").size(2).cells(List.of("J9", "J10")).sunk(false).build()))
                        .build())
                .currentTurnPlayerId(1L)
                .build();
    }

    private String extractEventName(SseEmitter.SseEventBuilder builder) {
        return builder.build().stream()
                .map(ResponseBodyEmitter.DataWithMediaType::getData)
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .filter(s -> s.startsWith("event:"))
                .findFirst()
                .map(s -> s.split("\\R")[0].substring("event:".length()).trim())
                .orElse(null);
    }

    private MatchEvent extractMatchEvent(SseEmitter.SseEventBuilder builder) {
        Set<ResponseBodyEmitter.DataWithMediaType> parts = builder.build();
        return parts.stream()
                .map(ResponseBodyEmitter.DataWithMediaType::getData)
                .filter(MatchEvent.class::isInstance)
                .map(MatchEvent.class::cast)
                .findFirst()
                .orElse(null);
    }

    @Test
    void subscribe_ShouldSendInitialConnectedEvent() throws IOException {
        SseEmitter emitter = mock(SseEmitter.class);
        emitterQueue.add(emitter);
        Match match = sampleMatch();

        SseEmitter result = publisher.subscribe("match-1", 1L, MatchResponse.forPlayer(match, 1L));

        assertSame(emitter, result);
        ArgumentCaptor<SseEmitter.SseEventBuilder> captor = ArgumentCaptor.forClass(SseEmitter.SseEventBuilder.class);
        verify(emitter).send(captor.capture());
        assertEquals("CONNECTED", extractEventName(captor.getValue()));
        MatchEvent event = extractMatchEvent(captor.getValue());
        assertNotNull(event);
        assertEquals("CONNECTED", event.type());
        assertEquals("Alice", event.match().myUsername());
    }

    @Test
    void subscribe_ShouldReplaceAndCompletePreviousEmitter() {
        SseEmitter first = mock(SseEmitter.class);
        SseEmitter second = mock(SseEmitter.class);
        emitterQueue.add(first);
        emitterQueue.add(second);
        MatchResponse initial = MatchResponse.forPlayer(sampleMatch(), 1L);

        publisher.subscribe("match-1", 1L, initial);
        publisher.subscribe("match-1", 1L, initial);

        verify(first).complete();
    }

    @Test
    void publishShot_ShouldSendMaskedViewToEachParticipant() throws IOException {
        SseEmitter p1Emitter = mock(SseEmitter.class);
        SseEmitter p2Emitter = mock(SseEmitter.class);
        emitterQueue.add(p1Emitter);
        emitterQueue.add(p2Emitter);
        Match match = sampleMatch();

        publisher.subscribe("match-1", 1L, MatchResponse.forPlayer(match, 1L));
        publisher.subscribe("match-1", 2L, MatchResponse.forPlayer(match, 2L));
        reset(p1Emitter, p2Emitter);

        publisher.publishShot(match, "SHOT_FIRED", "Alice", "J9", true, false);

        ArgumentCaptor<SseEmitter.SseEventBuilder> p1Captor = ArgumentCaptor.forClass(SseEmitter.SseEventBuilder.class);
        ArgumentCaptor<SseEmitter.SseEventBuilder> p2Captor = ArgumentCaptor.forClass(SseEmitter.SseEventBuilder.class);
        verify(p1Emitter).send(p1Captor.capture());
        verify(p2Emitter).send(p2Captor.capture());

        MatchEvent p1Event = extractMatchEvent(p1Captor.getValue());
        MatchEvent p2Event = extractMatchEvent(p2Captor.getValue());

        assertEquals("SHOT_FIRED", p1Event.type());
        assertEquals("J9", p1Event.coordinate());
        assertEquals(Boolean.TRUE, p1Event.hit());
        assertEquals(Boolean.FALSE, p1Event.sunk());
        assertEquals(1, p1Event.match().myBoard().ships().size());
        assertEquals(List.of("A1", "A2"), p1Event.match().myBoard().ships().get(0).cells());
        assertEquals(1, p1Event.match().opponentBoard().ships().size());
        assertTrue(p1Event.match().opponentBoard().ships().get(0).cells().isEmpty());

        assertEquals("SHOT_FIRED", p2Event.type());
        assertEquals("Bob", p2Event.match().myUsername());
        assertEquals(1, p2Event.match().myBoard().ships().size());
        assertEquals(List.of("J9", "J10"), p2Event.match().myBoard().ships().get(0).cells());
        assertEquals(1, p2Event.match().opponentBoard().ships().size());
        assertTrue(p2Event.match().opponentBoard().ships().get(0).cells().isEmpty());
    }

    @Test
    void publishToBoth_ShouldSendPersonalizedStateEvents() throws IOException {
        SseEmitter p1Emitter = mock(SseEmitter.class);
        SseEmitter p2Emitter = mock(SseEmitter.class);
        emitterQueue.add(p1Emitter);
        emitterQueue.add(p2Emitter);
        Match match = sampleMatch();

        publisher.subscribe("match-1", 1L, MatchResponse.forPlayer(match, 1L));
        publisher.subscribe("match-1", 2L, MatchResponse.forPlayer(match, 2L));
        reset(p1Emitter, p2Emitter);

        publisher.publishToBoth(match, "BATTLE_STARTED", "Bob");

        ArgumentCaptor<SseEmitter.SseEventBuilder> p1Captor = ArgumentCaptor.forClass(SseEmitter.SseEventBuilder.class);
        ArgumentCaptor<SseEmitter.SseEventBuilder> p2Captor = ArgumentCaptor.forClass(SseEmitter.SseEventBuilder.class);
        verify(p1Emitter).send(p1Captor.capture());
        verify(p2Emitter).send(p2Captor.capture());

        assertEquals("Alice", extractMatchEvent(p1Captor.getValue()).match().myUsername());
        assertEquals("Bob", extractMatchEvent(p2Captor.getValue()).match().myUsername());
    }

    @Test
    void sendHeartbeats_ShouldRemoveAndCompleteDeadEmitters() throws IOException {
        SseEmitter emitter = mock(SseEmitter.class);
        emitterQueue.add(emitter);
        publisher.subscribe("match-1", 1L, MatchResponse.forPlayer(sampleMatch(), 1L));
        reset(emitter);

        doThrow(new IOException("broken pipe")).when(emitter).send(any(SseEmitter.SseEventBuilder.class));

        publisher.sendHeartbeats();
        verify(emitter).complete();

        reset(emitter);
        publisher.sendHeartbeats();
        verifyNoInteractions(emitter);
    }
}
