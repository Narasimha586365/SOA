package com.quickbite.auth.security;

/**
 * The authenticated caller extracted from a validated JWT.
 *
 * @param userId database id of the user
 * @param email  subject / email of the user
 * @param name   display name
 * @param role   granted role (USER / RESTAURANT_OWNER / ADMIN)
 */
public record AuthenticatedUser(Long userId, String email, String name, String role) {
}
