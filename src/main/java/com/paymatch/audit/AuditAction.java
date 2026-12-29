package com.paymatch.audit;

public enum AuditAction {

	IMPORT_ADDED("IMPORT_BATCH"),
	IMPORT_UNDONE("IMPORT_BATCH");

	private final String entityType;

	AuditAction(String entityType) {
		this.entityType = entityType;
	}

	String entityType() {
		return entityType;
	}

}
