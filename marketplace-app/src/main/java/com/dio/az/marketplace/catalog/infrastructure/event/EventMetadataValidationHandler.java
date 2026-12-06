package com.dio.az.marketplace.catalog.infrastructure.event;

import com.dio.az.marketplace.catalog.infrastructure.persistence.entity.EventMetadata;
import com.dio.az.marketplace.catalog.infrastructure.persistence.repository.EventMetadataEntityRepository;
import org.springframework.data.rest.core.annotation.HandleBeforeCreate;
import org.springframework.data.rest.core.annotation.HandleBeforeSave;
import org.springframework.data.rest.core.annotation.RepositoryEventHandler;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
@RepositoryEventHandler
public class EventMetadataValidationHandler {

    private final EventMetadataEntityRepository repository;

    public EventMetadataValidationHandler(EventMetadataEntityRepository repository) {
        this.repository = repository;
    }

    @HandleBeforeCreate
    public void handleBeforeCreate(EventMetadata metadata) {
        validateStructure(metadata);
    }

    @HandleBeforeSave
    public void handleBeforeSave(EventMetadata metadata) {

        validateStructure(metadata);

        EventMetadata existing = repository.findById(metadata.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Event metadata not found"
                ));

        Set<String> existingSectors = getSectorNames(existing);
        Set<String> updatedSectors = getSectorNames(metadata);

        Set<SeatIdentity> existingSeats = getSeatIdentities(existing);
        Set<SeatIdentity> updatedSeats = getSeatIdentities(metadata);

        if (!existingSectors.equals(updatedSectors)
                || !existingSeats.equals(updatedSeats)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Event sectors and seats cannot be modified after creation"
            );
        }
    }

    private void validateStructure(EventMetadata metadata) {

        List<EventMetadata.Sector> sectors = metadata.getSectors() == null
                ? List.of()
                : metadata.getSectors();

        List<EventMetadata.Seat> seats = metadata.getSeats() == null
                ? List.of()
                : metadata.getSeats();

        Set<String> sectorNames = new HashSet<>();

        for (EventMetadata.Sector sector : sectors) {

            if (sector.getName() == null || sector.getName().isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Sector name cannot be empty"
                );
            }

            String normalizedName = normalize(sector.getName());

            if (!sectorNames.add(normalizedName)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Duplicate sector name: " + sector.getName()
                );
            }
        }

        Set<SeatIdentity> seatIdentities = new HashSet<>();

        for (EventMetadata.Seat seat : seats) {

            if (seat.getCode() == null || seat.getCode().isBlank()
                    || seat.getSectorName() == null || seat.getSectorName().isBlank()) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Seat code and sector name cannot be empty"
                );
            }

            String sectorName = normalize(seat.getSectorName());
            String seatCode = normalize(seat.getCode());

            if (!sectorNames.contains(sectorName)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Seat references a non-existent sector: " + seat.getSectorName()
                );
            }

            SeatIdentity identity = new SeatIdentity(sectorName, seatCode);

            if (!seatIdentities.add(identity)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Duplicate seat code in sector: " + seat.getCode()
                );
            }
        }
    }

    private Set<String> getSectorNames(EventMetadata metadata) {
        if (metadata.getSectors() == null) {
            return Set.of();
        }

        return metadata.getSectors().stream()
                .map(EventMetadata.Sector::getName)
                .collect(java.util.stream.Collectors.toSet());
    }

    private Set<SeatIdentity> getSeatIdentities(EventMetadata metadata) {
        if (metadata.getSeats() == null) {
            return Set.of();
        }

        return metadata.getSeats().stream()
                .map(seat -> new SeatIdentity(
                        seat.getSectorName(),
                        seat.getCode()
                ))
                .collect(java.util.stream.Collectors.toSet());
    }

    private String normalize(String value) {
        return value.strip();
    }
    private record SeatIdentity(String sectorName, String seatCode) {
    }
}