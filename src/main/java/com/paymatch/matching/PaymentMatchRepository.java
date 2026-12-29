package com.paymatch.matching;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

interface PaymentMatchRepository extends Repository<PaymentMatch, UUID> {

	Optional<PaymentMatch> findByWorkspaceIdAndId(UUID workspaceId, UUID id);

	Optional<PaymentMatch> findByWorkspaceIdAndRequestId(UUID workspaceId, UUID requestId);

	@Query(nativeQuery = true, value = """
			SELECT id FROM payment_match
			WHERE workspace_id = :workspaceId AND status = 'SUGGESTED' AND confidence = 'STRONG'""")
	List<UUID> findStrongSuggestionIds(UUID workspaceId);

	/** Loads the payments and invoices too, to avoid separate queries for each match. */
	@Query("""
			SELECT m FROM PaymentMatch m JOIN FETCH m.payment JOIN FETCH m.allocations a JOIN FETCH a.invoice
			WHERE m.workspaceId = :workspaceId AND m.id IN :ids ORDER BY m.id""")
	List<PaymentMatch> findWithDetails(UUID workspaceId, List<UUID> ids);

	PaymentMatch save(PaymentMatch match);

	void flush();

}
