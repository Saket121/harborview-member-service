package com.harborview.member.service.impl;

import com.harborview.member.service.NicknameResolver;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Default implementation of {@link NicknameResolver}.
 * Conservative: only well-known English-language and common
 * Spanish-language variants are included.
 */
@Service
public class NicknameResolverImpl implements NicknameResolver {

    private final Map<String, String> nicknameToCanonical;

    public NicknameResolverImpl() {
        nicknameToCanonical = new HashMap<>();
        addGroup("william", "bill", "billy", "will", "willy", "willie");
        addGroup("elizabeth", "liz", "lizzie", "beth", "eliza", "betty", "betsy");
        addGroup("alejandro", "alex");
        addGroup("robert", "bob", "bobby", "rob", "robbie");
        addGroup("patricia", "pat", "patty", "trish");
        addGroup("katherine", "kate", "kathy", "katie", "cathy", "catherine");
        addGroup("margaret", "maggie", "meg", "peggy", "marge", "margie");
        addGroup("michael", "mike", "mikey");
        addGroup("richard", "rick", "dick", "richie");
        addGroup("james", "jim", "jimmy", "jamie");
        addGroup("joseph", "joe", "joey");
        addGroup("thomas", "tom", "tommy");
        addGroup("charles", "charlie", "chuck");
        addGroup("edward", "ed", "eddie", "ted", "teddy");
        addGroup("francisco", "frank", "paco");
        addGroup("guadalupe", "lupe");
        addGroup("dolores", "lola", "dolly");
        addGroup("jonathan", "jon", "john");
    }

    private void addGroup(String canonical, String... nicknames) {
        nicknameToCanonical.put(canonical, canonical);
        for (String nick : nicknames) {
            nicknameToCanonical.put(nick, canonical);
        }
    }

    @Override
    public String normalize(String firstName) {
        if (firstName == null || firstName.isBlank()) {
            return "";
        }
        String lower = firstName.trim().toLowerCase(Locale.ROOT);
        return nicknameToCanonical.getOrDefault(lower, lower);
    }

    @Override
    public boolean areSamePerson(String name1, String name2) {
        return normalize(name1).equals(normalize(name2));
    }
}
