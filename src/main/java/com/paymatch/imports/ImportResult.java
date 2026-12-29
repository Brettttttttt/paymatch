package com.paymatch.imports;

import java.util.List;
import java.util.UUID;

public record ImportResult(UUID importId, int rowsAdded, List<SkippedRow> skipped) {

	/** A row that was already imported. */
	public record SkippedRow(int row, String summary) {
	}

}
