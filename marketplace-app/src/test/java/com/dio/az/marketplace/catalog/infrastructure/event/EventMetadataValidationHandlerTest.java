package com.dio.az.marketplace.catalog.infrastructure.event;

import com.dio.az.marketplace.catalog.infrastructure.persistence.entity.EventMetadata;
import com.dio.az.marketplace.catalog.infrastructure.persistence.repository.EventMetadataEntityRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventMetadataValidationHandlerTest {

    @Mock
    private EventMetadataEntityRepository repository;

    @InjectMocks
    private EventMetadataValidationHandler handler;

    private static final String METADATA_ID = "444bbceff21f5bcaa69f1";

    @Test
    void shouldAcceptValidEventMetadata() {

        EventMetadata metadata = createValidMetadata();

        assertThatCode(() -> handler.handleBeforeCreate(metadata))
                .doesNotThrowAnyException();
    }
    @Test
    void shouldRejectSectorNameUpdateWithWhitespaceChange() {

        EventMetadata existing = createValidMetadata();
        EventMetadata updated = createValidMetadata();

        updated.getSectors().getFirst().setName(" VIP ");

        when(repository.findById(METADATA_ID))
                .thenReturn(Optional.of(existing));

        assertStatus(
                HttpStatus.CONFLICT,
                () -> handler.handleBeforeSave(updated)
        );
    }

    @Test
    void shouldRejectSeatCodeUpdateWithWhitespaceChange() {

        EventMetadata existing = createValidMetadata();
        EventMetadata updated = createValidMetadata();

        updated.getSeats().getFirst().setCode(" VIP-A1 ");

        when(repository.findById(METADATA_ID))
                .thenReturn(Optional.of(existing));

        assertStatus(
                HttpStatus.CONFLICT,
                () -> handler.handleBeforeSave(updated)
        );
    }
    @Test
    void shouldRejectSeatSectorNameUpdateWithWhitespaceChange() {

        EventMetadata existing = createValidMetadata();
        EventMetadata updated = createValidMetadata();

        updated.getSeats().getFirst().setSectorName(" VIP ");

        when(repository.findById(METADATA_ID))
                .thenReturn(Optional.of(existing));

        assertStatus(
                HttpStatus.CONFLICT,
                () -> handler.handleBeforeSave(updated)
        );
    }

    @Test
    void shouldRejectDuplicatedSectorNames() {

        EventMetadata metadata = createValidMetadata();

        metadata.setSectors(List.of(
                new EventMetadata.Sector("VIP", new BigDecimal("150.00")),
                new EventMetadata.Sector("VIP", new BigDecimal("300.00"))
        ));

        assertStatus(
                HttpStatus.BAD_REQUEST,
                () -> handler.handleBeforeCreate(metadata)
        );
    }

    @Test
    void shouldAllowSectorNamesThatDifferOnlyByCase() {

        EventMetadata metadata = createValidMetadata();

        metadata.setSectors(List.of(
                new EventMetadata.Sector("VIP", new BigDecimal("150.00")),
                new EventMetadata.Sector("Vip", new BigDecimal("300.00"))
        ));

        metadata.setSeats(List.of(
                new EventMetadata.Seat("A01", "VIP"),
                new EventMetadata.Seat("B01", "Vip")
        ));

        assertThatCode(() -> handler.handleBeforeCreate(metadata))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldRejectSectorNamesThatDifferOnlyByWhitespace() {

        EventMetadata metadata = createValidMetadata();

        metadata.setSectors(List.of(
                new EventMetadata.Sector("VIP", new BigDecimal("150.00")),
                new EventMetadata.Sector(" VIP ", new BigDecimal("300.00"))
        ));

        assertStatus(
                HttpStatus.BAD_REQUEST,
                () -> handler.handleBeforeCreate(metadata)
        );
    }

    @Test
    void shouldRejectSeatReferencingNonExistentSector() {

        EventMetadata metadata = createValidMetadata();

        metadata.setSeats(List.of(
                new EventMetadata.Seat("A1", "NON_EXISTENT")
        ));

        assertStatus(
                HttpStatus.BAD_REQUEST,
                () -> handler.handleBeforeCreate(metadata)
        );
    }

    @Test
    void shouldRejectDuplicatedSeatCodesWithinSameSector() {

        EventMetadata metadata = createValidMetadata();

        metadata.setSeats(List.of(
                new EventMetadata.Seat("A01", "VIP"),
                new EventMetadata.Seat("A01", "VIP")
        ));

        assertStatus(
                HttpStatus.BAD_REQUEST,
                () -> handler.handleBeforeCreate(metadata)
        );
    }

    @Test
    void shouldAllowSeatCodesThatDifferOnlyByCaseWithinSameSector() {

        EventMetadata metadata = createValidMetadata();

        metadata.setSeats(List.of(
                new EventMetadata.Seat("A01", "VIP"),
                new EventMetadata.Seat("a01", "VIP")
        ));

        assertThatCode(() -> handler.handleBeforeCreate(metadata))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldAllowSameSeatCodeInDifferentSectors() {

        EventMetadata metadata = createValidMetadata();

        metadata.setSectors(List.of(
                new EventMetadata.Sector("VIP", new BigDecimal("300.00")),
                new EventMetadata.Sector("GENERAL", new BigDecimal("150.00"))
        ));

        metadata.setSeats(List.of(
                new EventMetadata.Seat("A01", "VIP"),
                new EventMetadata.Seat("A01", "GENERAL")
        ));

        assertThatCode(() -> handler.handleBeforeCreate(metadata))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldAllowSectorPriceUpdate() {

        EventMetadata existing = createValidMetadata();
        EventMetadata updated = createValidMetadata();

        updated.getSectors().get(0).setPrice(new BigDecimal("200.00"));

        when(repository.findById(METADATA_ID))
                .thenReturn(Optional.of(existing));

        assertThatCode(() -> handler.handleBeforeSave(updated))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldRejectSectorNameUpdate() {

        EventMetadata existing = createValidMetadata();
        EventMetadata updated = createValidMetadata();

        updated.getSectors().getFirst().setName("PREMIUM");

        updated.getSeats().get(0).setSectorName("PREMIUM");
        updated.getSeats().get(1).setSectorName("PREMIUM");

        when(repository.findById(METADATA_ID))
                .thenReturn(Optional.of(existing));

        assertStatus(
                HttpStatus.CONFLICT,
                () -> handler.handleBeforeSave(updated)
        );
    }

    @Test
    void shouldRejectSectorNameUpdateThatDiffersOnlyByCase() {

        EventMetadata existing = createValidMetadata();
        EventMetadata updated = createValidMetadata();

        updated.getSectors().getFirst().setName("Vip");

        updated.getSeats().get(0).setSectorName("Vip");
        updated.getSeats().get(1).setSectorName("Vip");

        when(repository.findById(METADATA_ID))
                .thenReturn(Optional.of(existing));

        assertStatus(
                HttpStatus.CONFLICT,
                () -> handler.handleBeforeSave(updated)
        );
    }

    @Test
    void shouldRejectSeatCodeUpdate() {

        EventMetadata existing = createValidMetadata();
        EventMetadata updated = createValidMetadata();

        updated.getSeats().get(0).setCode("A99");

        when(repository.findById(METADATA_ID))
                .thenReturn(Optional.of(existing));

        assertStatus(
                HttpStatus.CONFLICT,
                () -> handler.handleBeforeSave(updated)
        );
    }

    @Test
    void shouldRejectSeatCodeUpdateThatDiffersOnlyByCase() {

        EventMetadata existing = createValidMetadata();
        EventMetadata updated = createValidMetadata();

        updated.getSeats().get(0).setCode("vip-a1");

        when(repository.findById(METADATA_ID))
                .thenReturn(Optional.of(existing));

        assertStatus(
                HttpStatus.CONFLICT,
                () -> handler.handleBeforeSave(updated)
        );
    }

    @Test
    void shouldRejectSeatSectorTransfer() {

        EventMetadata existing = createValidMetadata();
        EventMetadata updated = createValidMetadata();

        updated.getSeats().get(0).setSectorName("GENERAL");

        when(repository.findById(METADATA_ID))
                .thenReturn(Optional.of(existing));

        assertStatus(
                HttpStatus.CONFLICT,
                () -> handler.handleBeforeSave(updated)
        );
    }

    private EventMetadata createValidMetadata() {

        EventMetadata metadata = new EventMetadata();

        metadata.setId(METADATA_ID);
        metadata.setEventId(UUID.randomUUID());
        metadata.setEventDescription("CCXP 2027");

        metadata.setSectors(List.of(
                new EventMetadata.Sector("VIP", new BigDecimal("300.00")),
                new EventMetadata.Sector("GENERAL", new BigDecimal("150.00"))
        ));

        metadata.setSeats(List.of(
                new EventMetadata.Seat("VIP-A1", "VIP"),
                new EventMetadata.Seat("VIP-A2", "VIP"),
                new EventMetadata.Seat("GEN-B1", "GENERAL"),
                new EventMetadata.Seat("GEN-B2", "GENERAL")
        ));

        return metadata;
    }

    private void assertStatus(HttpStatus expectedStatus, Runnable operation) {

        assertThatThrownBy(operation::run)
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> {
                    ResponseStatusException responseException =
                            (ResponseStatusException) exception;

                    assertThat(responseException.getStatusCode())
                            .isEqualTo(expectedStatus);
                });
    }
}