package com.paymatch.audit;

public enum AuditAction {

	IMPORT_ADDED("IMPORT_BATCH"),
	IMPORT_UNDONE("IMPORT_BATCH"),
	MATCH_CONFIRMED("PAYMENT_MATCH"),
	MATCH_REJECTED("PAYMENT_MATCH"),
	MATCH_REVERSED("PAYMENT_MATCH"),
	MONEY_EXPLAINED("MONEY_EXPLANATION"),
	EXPLANATION_REVERSED("MONEY_EXPLANATION"),
	INVOICE_VOIDED("INVOICE");

	private final String entityType;

	AuditAction(String entityType) {
		this.entityType = entityType;
	}

	String entityType() {
		return entityType;
	}

}
