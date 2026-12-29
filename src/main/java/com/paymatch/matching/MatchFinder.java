package com.paymatch.matching;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.paymatch.identity.Actor;
import com.paymatch.identity.WorkspaceLock;

/** Brings the open suggestions up to date with the current invoices and payments. */
@Service
public class MatchFinder {

	private final WorkspaceLock lock;

	private final SuggestionStore store;

	MatchFinder(WorkspaceLock lock, SuggestionStore store) {
		this.lock = lock;
		this.store = store;
	}

	/**
	 * Suggestions that are still right are left alone, so running this twice changes nothing.
	 * @return how many suggestions were added
	 */
	@Transactional
	public int findMatches(Actor actor) {
		UUID workspaceId = actor.workspaceId();
		lock.acquire(workspaceId);

		MatchingRules rules = new MatchingRules(store.openInvoices(workspaceId), store.rejected(workspaceId));
		Map<Suggestion, UUID> outdated = store.openSuggestions(workspaceId);
		List<Suggestion> added = new ArrayList<>();
		for (OpenPayment payment : store.openPayments(workspaceId)) {
			for (Suggestion suggestion : rules.suggest(payment)) {
				if (outdated.remove(suggestion) == null) {
					added.add(suggestion);
				}
			}
		}
		store.supersede(outdated.values());
		store.add(workspaceId, added);
		return added.size();
	}

}
