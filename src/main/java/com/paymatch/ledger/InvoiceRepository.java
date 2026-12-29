package com.paymatch.ledger;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

public interface InvoiceRepository extends Repository<Invoice, UUID> {

	Optional<Invoice> findByWorkspaceIdAndId(UUID workspaceId, UUID id);

	List<Invoice> findByWorkspaceIdAndIdIn(UUID workspaceId, Collection<UUID> ids);

	void flush();

}
