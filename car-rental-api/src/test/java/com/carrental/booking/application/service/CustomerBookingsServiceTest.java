package com.carrental.booking.application.service;

import com.carrental.booking.application.port.in.CancelBookingUseCase;
import com.carrental.booking.application.port.in.CreateBookingUseCase;
import com.carrental.booking.application.port.in.DeclareDepositUseCase;
import com.carrental.booking.application.port.in.GetBookingUseCase;
import com.carrental.booking.application.port.in.SearchBookingsUseCase;
import com.carrental.booking.application.query.SearchBookingsQuery;
import com.carrental.booking.application.view.BookingListItem;
import com.carrental.booking.application.view.BookingsPage;
import com.carrental.booking.domain.BookingStatus;
import com.carrental.branch.api.BranchDirectory;
import com.carrental.branch.api.BranchDisplayRef;
import com.carrental.vehicle.api.VehicleDisplayDirectory;
import com.carrental.vehicle.api.VehicleDisplayRef;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** BR-808: mỗi trang chỉ gọi một lượt đọc mỗi nguồn, vẫn đọc được khi danh mục thiếu một bản ghi. */
class CustomerBookingsServiceTest {
    private static final SearchBookingsQuery QUERY = SearchBookingsQuery.from(3, null);
    private final SearchBookingsUseCase search = mock(SearchBookingsUseCase.class);
    private final VehicleDisplayDirectory vehicles = mock(VehicleDisplayDirectory.class);
    private final BranchDirectory branches = mock(BranchDirectory.class);
    private final CustomerBookingsService service = new CustomerBookingsService(mock(CreateBookingUseCase.class),
            mock(GetBookingUseCase.class), search, mock(CancelBookingUseCase.class), mock(DeclareDepositUseCase.class),
            vehicles, branches);

    /** Gộp mã trùng, giữ thứ tự, cursor và trả null độc lập cho mỗi trường bị thiếu. */
    @Test
    void readsOnlyOneBatchPerDirectoryAndKeepsPageOrder() {
        var first = item("DT-2611-TEST03", "XE-TEST01", "CN-TEST01");
        var second = item("DT-2611-TEST02", "XE-TEST02", "CN-TEST01");
        var third = item("DT-2611-TEST01", "XE-TEST01", "CN-TEST02");
        var vehicleCodes = Set.of("XE-TEST01", "XE-TEST02");
        var branchCodes = Set.of("CN-TEST01", "CN-TEST02");
        var vehicle = new VehicleDisplayRef("XE-TEST01", "Toyota", "Vios", 123L);
        var branch = new BranchDisplayRef("CN-TEST01", "Chi nhánh thử", "Địa chỉ thử");
        when(search.search(QUERY)).thenReturn(new BookingsPage(List.of(first, second, third), "next", true));
        when(vehicles.findByCodes(vehicleCodes)).thenReturn(Map.of(vehicle.code(), vehicle));
        when(branches.findDisplayByCodes(branchCodes)).thenReturn(Map.of(branch.code(), branch));

        var result = service.search(QUERY);

        assertEquals("next", result.nextCursor());
        assertTrue(result.hasMore());
        assertEquals(first, result.items().get(0).booking());
        assertEquals(second, result.items().get(1).booking());
        assertEquals(third, result.items().get(2).booking());
        assertEquals(vehicle, result.items().get(0).vehicle());
        assertEquals(branch, result.items().get(0).branch());
        assertNull(result.items().get(1).vehicle());
        assertEquals(branch, result.items().get(1).branch());
        assertEquals(vehicle, result.items().get(2).vehicle());
        assertNull(result.items().get(2).branch());
        verify(vehicles).findByCodes(vehicleCodes);
        verify(branches).findDisplayByCodes(branchCodes);
        verifyNoMoreInteractions(vehicles, branches);
    }

    /** Trang rỗng không gọi cổng xe hoặc chi nhánh. */
    @Test
    void doesNotReadDisplayForAnEmptyPage() {
        when(search.search(QUERY)).thenReturn(new BookingsPage(List.of(), null, false));

        var result = service.search(QUERY);

        assertEquals(List.of(), result.items());
        assertNull(result.nextCursor());
        assertFalse(result.hasMore());
        verifyNoInteractions(vehicles, branches);
    }

    /** Dữ liệu thử của trang đã lọc quyền và sắp xếp sẵn. */
    private static BookingListItem item(String code, String vehicle, String branch) {
        Instant at = Instant.parse("2026-11-10T03:00:00Z");
        return new BookingListItem(code, vehicle, branch, at.plusSeconds(7200), at.plusSeconds(14400),
                BookingStatus.CANCELLED, 100_000, 30_000, 70_000, at.plusSeconds(3600), at);
    }
}
