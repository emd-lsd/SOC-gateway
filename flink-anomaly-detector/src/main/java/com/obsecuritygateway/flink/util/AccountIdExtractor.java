package com.obsecuritygateway.flink.util;

import java.io.Serializable;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AccountIdExtractor implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final Pattern ACCOUNT_PATH = Pattern.compile("^/api/v1/accounts/([^/?#]+)(?:[/?#].*)?$");

    public Optional<String> extract(String endpoint) {
        if (endpoint == null || endpoint.isBlank()) {
            return Optional.empty();
        }

        Matcher matcher = ACCOUNT_PATH.matcher(endpoint);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        return Optional.of(matcher.group(1));
    }
}
