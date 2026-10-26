package org.calcount.food.diary;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

public record DayResponse(
        @Schema(description = "The local day") LocalDate date,
        @Schema(description = "Live entries of the day, oldest first") List<EntryView> entries,
        @Schema(description = "Their totals") DayTotals totals) {}
