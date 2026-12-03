package com.indiaps.production.service;

import com.indiaps.production.model.ProductionEntry;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public class EntryService {

    private static final Set<String> ALLOWED_MACHINES = Set.of("IMM-01", "IMM-02", "IMM-03");

    private final EntryStore store;

    public interface EntryStore {
        ProductionEntry createEntry(ProductionEntry entry);
        List<ProductionEntry> listEntries(String machineId, String shiftDate);
        ProductionEntry updateEntry(String entryId, ProductionEntry updatedFields);
        boolean deleteEntry(String entryId);
    }

    public EntryService(EntryStore store) {
        this.store = store;
    }

    public void validateEntry(ProductionEntry entry) {
        if (entry == null) {
            throw new ValidationException("Entry payload is required.");
        }

        // Rule 1: machineId in {IMM-01, IMM-02, IMM-03}, hour in 0..23
        if (entry.getMachineId() == null || !ALLOWED_MACHINES.contains(entry.getMachineId())) {
            throw new ValidationException("machineId must be one of: IMM-01, IMM-02, IMM-03.");
        }
        if (entry.getShiftDate() == null || entry.getShiftDate().isBlank()) {
            throw new ValidationException("shiftDate is required.");
        }
        if (entry.getHour() < 0 || entry.getHour() > 23) {
            throw new ValidationException("hour must be between 0 and 23.");
        }

        // Rule 2: producedQty >= 0, rejectedQty >= 0, rejectedQty <= producedQty
        if (entry.getProducedQty() < 0) {
            throw new ValidationException("producedQty must not be negative.");
        }
        if (entry.getRejectedQty() < 0) {
            throw new ValidationException("rejectedQty must not be negative.");
        }
        if (entry.getRejectedQty() > entry.getProducedQty()) {
            throw new ValidationException("rejectedQty cannot be greater than producedQty.");
        }
    }

    public ProductionEntry create(ProductionEntry entry) {
        validateEntry(entry);
        if (entry.getEntryId() == null || entry.getEntryId().isBlank()) {
            entry.setEntryId(UUID.randomUUID().toString());
        }
        return store.createEntry(entry);
    }

    public List<ProductionEntry> listByMachineAndDate(String machineId, String shiftDate) {
        if (machineId == null || !ALLOWED_MACHINES.contains(machineId)) {
            throw new ValidationException("machineId must be one of: IMM-01, IMM-02, IMM-03.");
        }
        if (shiftDate == null || shiftDate.isBlank()) {
            throw new ValidationException("date is required.");
        }
        return store.listEntries(machineId, shiftDate);
    }

    public ProductionEntry update(String entryId, ProductionEntry updatedFields) {
        if (entryId == null || entryId.isBlank()) {
            throw new ValidationException("entryId is required.");
        }
        validateEntry(updatedFields);
        updatedFields.setEntryId(entryId);
        return store.updateEntry(entryId, updatedFields);
    }

    public boolean delete(String entryId) {
        if (entryId == null || entryId.isBlank()) {
            throw new ValidationException("entryId is required.");
        }
        return store.deleteEntry(entryId);
    }

    public static class ValidationException extends RuntimeException {
        public ValidationException(String message) {
            super(message);
        }
    }

    public static class DuplicateEntryException extends RuntimeException {
        public DuplicateEntryException(String message) {
            super(message);
        }
    }

    public static class NotFoundException extends RuntimeException {
        public NotFoundException(String message) {
            super(message);
        }
    }
}