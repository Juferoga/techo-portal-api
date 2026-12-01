package co.techo.portal.web;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DemoStatusController {

    @GetMapping("/demo-status")
    Map<String, String> status() {
        return Map.of("status", "DEMO");
    }
}
