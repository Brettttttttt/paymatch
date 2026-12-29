package com.paymatch.identity;

import java.util.UUID;

/** The person acting, and the only workspace they may touch. */
public record Actor(UUID workspaceId, UUID userId) {
}
