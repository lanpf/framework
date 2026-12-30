package com.cloud.framework.core.request;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ClientAppRequest extends AppRequest implements ClientContext {
    private String clientId;

    public ClientAppRequest(
            String appId,
            String appPlatform,
            String appVersion,
            String clientId
    ) {
        super(appId, appPlatform, appVersion);
        this.clientId = clientId;
    }
}
