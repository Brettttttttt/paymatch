package com.paymatch.api;

import java.util.UUID;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.paymatch.identity.Actor;
import com.paymatch.matching.ManualMatch;
import com.paymatch.matching.MatchDecisions;
import com.paymatch.matching.MatchFinder;
import com.paymatch.matching.MatchResult;

@RestController
@RequestMapping("/api/matches")
class MatchController {

	private final MatchDecisions decisions;

	private final MatchFinder finder;

	MatchController(MatchDecisions decisions, MatchFinder finder) {
		this.decisions = decisions;
		this.finder = finder;
	}

	record Found(int added) {
	}

	record Confirmed(int confirmed) {
	}

	@PostMapping
	MatchResult matchByHand(@CurrentActor Actor actor, @RequestBody ManualMatch request) {
		return decisions.matchByHand(actor, request);
	}

	@PostMapping("/find")
	Found find(@CurrentActor Actor actor) {
		return new Found(finder.findMatches(actor));
	}

	@PostMapping("/confirm-strong")
	Confirmed confirmStrong(@CurrentActor Actor actor) {
		return new Confirmed(decisions.confirmStrong(actor));
	}

	@PostMapping("/{id}/confirm")
	MatchResult confirm(@CurrentActor Actor actor, @PathVariable UUID id) {
		return decisions.confirm(actor, id);
	}

	@PostMapping("/{id}/reject")
	MatchResult reject(@CurrentActor Actor actor, @PathVariable UUID id) {
		return decisions.reject(actor, id);
	}

	@PostMapping("/{id}/reverse")
	MatchResult reverse(@CurrentActor Actor actor, @PathVariable UUID id) {
		return decisions.reverse(actor, id);
	}

}
