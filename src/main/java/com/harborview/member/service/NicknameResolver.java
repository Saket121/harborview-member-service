package com.harborview.member.service;

/**
 * Resolves common first-name nicknames to a canonical form
 * for fuzzy duplicate matching.
 */
public interface NicknameResolver {

    String normalize(String firstName);

    boolean areSamePerson(String name1, String name2);
}
