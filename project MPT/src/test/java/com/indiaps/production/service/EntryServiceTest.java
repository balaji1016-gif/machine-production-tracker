package com.indiaps.production.service;

import com.indiaps.production.model.ProductionEntry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntryServiceTest {

    private InMemoryEntryStore store;
    private EntryService service;

    @BeforeEach
    void setUp() {
        store = new InMemoryEntryStore();
        service = new EntryService(store);
    }

    @Test
    void shouldCreateValidEntryForAllowedMachineAndHour() {
        ProductionEntry entry = new ProductionEntry(null, "IMM-02", "2026-12-04", 14, 200, 15);

        ProductionEntry created = service.create(entry);

        assertNotNull(created.getEntryId());
        assertEquals("IMM-02", created.getMachineId());
        assertEquals(14, created.getHour());
        assertEquals(200, created.getProducedQty());
        assertEquals(15, created.getRejectedQty());
    }

    @Test
    void shouldRejectInvalidMachineId() {
        ProductionEntry entry = new ProductionEntry(null, "IMM-99", "2026-12-04", 8, 100, 5);

        assertThrows(EntryService.ValidationException.class, () -> service.create(entry));
    }

    @Test
    void shouldRejectHourOutsideZeroToTwentyThree() {
        ProductionEntry lowHour = new ProductionEntry(null, "IMM-01", "2026-12-04", -1, 100, 5);
        ProductionEntry highHour = new ProductionEntry(null, "IMM-01", "2026-12-04", 24, 100, 5);

        assertThrows(EntryService.ValidationException.class, () -> service.create(lowHour));
        assertThrows(EntryService.ValidationException.class, () -> service.create(highHour));
    }

    @Test
    void shouldRejectNegativeQuantities() {
        ProductionEntry negProduced = new ProductionEntry(null, "IMM-01", "2026-12-04", 8, -10, 0);
        ProductionEntry negRejected = new ProductionEntry(null, "IMM-01", "2026-12-04", 8, 10, -1);

        assertThrows(EntryService.ValidationException.class, () -> service.create(negProduced));
        assertThrows(EntryService.ValidationException.class, () -> service.create(negRejected));
    }

    @Test
    void shouldRejectRejectedQtyGreaterThanProducedQty() {
        ProductionEntry entry = new ProductionEntry(null, "IMM-01", "2026-12-04", 8, 50, 51);

        assertThrows(EntryService.ValidationException.class, () -> service.create(entry));
    }

    @Test
    void shouldRejectDuplicateMachineDateAndHour() {
        ProductionEntry first = new ProductionEntry(null, "IMM-01", "2026-12-04", 8, 120, 4);
        ProductionEntry duplicate = new ProductionEntry(null, "IMM-01", "2026-12-04", 8, 150, 2);

        service.create(first);

        assertThrows(EntryService.DuplicateEntryException.class, () -> service.create(duplicate));
    }

    @Test
    void shouldAllowSameHourOnDifferentMachineOrDate() {
        service.create(new ProductionEntry(null, "IMM-01", "2026-12-04", 8, 120, 4));
        service.create(new ProductionEntry(null, "IMM-02", "2026-12-04", 8, 110, 3));
        ProductionEntry nextDay = service.create(new ProductionEntry(null, "IMM-01", "2026-12-05", 8, 130, 5));

        assertNotNull(nextDay.getEntryId());
        assertTrue(service.listByMachineAndDate("IMM-01", "2026-12-04").size() == 1);
    }

    private static class InMemoryEntryStore implements EntryService.EntryStore {
        private final List<ProductionEntry> items = new ArrayList<>();
        private final Set<String> compositeKeys = new HashSet<>();

        private String key(ProductionEntry e) {
            return e.getMachineId() + "#" + e.getShiftDate() + "#" + e.getHour();
        }

        @Override
        public ProductionEntry createEntry(ProductionEntry entry) {
            String k = key(entry);
            if (!compositeKeys.add(k)) {
                throw new EntryService.DuplicateEntryException("Duplicate entry for " + k);
            }
            items.add(entry);
            return entry;
        }

        @Override
        public List<ProductionEntry> listEntries(String machineId, String shiftDate) {
            return items.stream()
                    .filter(e -> machineId.equals(e.getMachineId()) && shiftDate.equals(e.getShiftDate()))
                    .collect(Collectors.toList());
        }

        @Override
        public ProductionEntry updateEntry(String entryId, ProductionEntry updatedFields) {
            for (int i = 0; i < items.size(); i++) {
                if (entryId.equals(items.get(i).getEntryId())) {
                    items.set(i, updatedFields);
                    return updatedFields;
                }
            }
            throw new EntryService.NotFoundException("Not found: " + entryId);
        }

        @Override
        public boolean deleteEntry(String entryId) {
            return items.removeIf(e -> entryId.equals(e.getEntryId()));
        }
    }
}