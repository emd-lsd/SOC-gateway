package com.obsecuritygateway.decision.dto;

import java.util.List;

public record RuntimeSettingsResponse(
        List<RuntimeSettingItem> items
) {

    public record RuntimeSettingItem(
            String group,
            String name,
            String value,
            String source,
            boolean editable,
            String note
    ) {
    }
}
