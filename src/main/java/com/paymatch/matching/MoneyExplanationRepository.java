package com.paymatch.matching;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

interface MoneyExplanationRepository extends Repository<MoneyExplanation, UUID> {

	Optional<MoneyExplanation> findByWorkspaceIdAndId(UUID workspaceId, UUID id);

	MoneyExplanation save(MoneyExplanation explanation);

	void flush();

}
