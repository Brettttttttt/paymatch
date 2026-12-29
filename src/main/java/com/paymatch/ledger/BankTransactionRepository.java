package com.paymatch.ledger;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

public interface BankTransactionRepository extends Repository<BankTransaction, UUID> {

	Optional<BankTransaction> findByWorkspaceIdAndId(UUID workspaceId, UUID id);

}
