package com.paymatch.api;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import com.paymatch.identity.Actor;
import com.paymatch.overview.Difference;
import com.paymatch.overview.Overview;
import com.paymatch.overview.Totals;

@RestController
class OverviewController {

	private final Overview overview;

	OverviewController(Overview overview) {
		this.overview = overview;
	}

	record BooksCheck(List<Difference> differences) {
	}

	@GetMapping("/api/overview")
	Totals totals(@CurrentActor Actor actor) {
		return overview.totals(actor);
	}

	@PostMapping("/api/overview/check")
	BooksCheck check(@CurrentActor Actor actor) {
		return new BooksCheck(overview.checkTheBooks(actor));
	}

}
