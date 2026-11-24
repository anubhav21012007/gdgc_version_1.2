package com.GDGC.demo.service;

/**
 * Tells the meeting service which department a signed-in user belongs to, so a meeting can be shown in full only to
 * the departments it was tagged to. Implement it as a @Component (see docs/MeetingUserDirectory.example.txt).
 *
 * FAIL-CLOSED: if no bean of this type exists, non-admin users get the full details of their OWN meetings only; every
 * other meeting reaches them as a stripped "conclusion only" view (no link, place, agenda or conductor).
 */
public interface MeetingUserDirectory {
    /** Department id of the user with this login name, or null when unknown. */
    String departmentIdOf(String username);

    /** The user's id as the dashboard knows it (used to recognise "conducted by"). Defaults to the login name. */
    default String userIdOf(String username) { return username; }
}
