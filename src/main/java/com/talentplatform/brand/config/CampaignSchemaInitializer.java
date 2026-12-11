package com.talentplatform.brand.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CampaignSchemaInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    public CampaignSchemaInitializer(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        List<String> statements = List.of(
                "ALTER TABLE campaigns MODIFY COLUMN brief TEXT",
                "ALTER TABLE campaigns MODIFY COLUMN call_sheet_notes TEXT",
                "ALTER TABLE campaigns MODIFY COLUMN application_instructions TEXT",
                "ALTER TABLE campaigns MODIFY COLUMN review_notes TEXT",
                "ALTER TABLE campaigns ADD COLUMN background_image_url TEXT",
                "ALTER TABLE campaigns ADD COLUMN background_attachment TEXT",
                "ALTER TABLE campaigns ADD COLUMN overlay_darkness TEXT",
                "ALTER TABLE campaigns ADD COLUMN execution_mode TEXT",
                "ALTER TABLE campaigns ADD COLUMN execution_mode_custom TEXT",
                "ALTER TABLE campaigns ADD COLUMN include_location_pin BIT(1) DEFAULT 0",
                "ALTER TABLE campaigns ADD COLUMN require_video_submission BIT(1) DEFAULT 0",
                "ALTER TABLE campaigns ADD COLUMN video_aspect_ratio TEXT",
                "ALTER TABLE campaigns ADD COLUMN video_max_duration TEXT",
                "ALTER TABLE campaigns ADD COLUMN video_script_brief TEXT"
        );
        for (String sql : statements) {
            try {
                jdbcTemplate.execute(sql);
            } catch (Exception ignored) {
                // Column already exists or handled by JPA ddl-auto
            }
        }
    }
}
