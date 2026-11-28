package com.quickbite.order.security;

/**
 * The authenticated caller extracted from a validated JWT.
 *
 * @param userId database id of the user (owner of the order)
 * @param email  subject / email of the user
 * @param name   display name used as the customer name
 * @param role   granted role (USER / ADMIN)
 */
public record AuthenticatedUser(Long userId, String email, String name, String role) {
}
