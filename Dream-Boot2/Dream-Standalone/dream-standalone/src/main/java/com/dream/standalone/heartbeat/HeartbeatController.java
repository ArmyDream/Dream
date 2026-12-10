package com.dream.standalone.heartbeat;

import com.dream.common.advice.annotation.IgnoreResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RequestMapping
@RestController
public class HeartbeatController {

    @GetMapping("/heartbeat")
    @IgnoreResponse
    public String heartbeat() {
        return "dream standalone service is running";
    }

}
