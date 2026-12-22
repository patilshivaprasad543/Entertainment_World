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
                "ALTER TABLE campaigns ADD COLUMN video_script_brief TEXT",
                "UPDATE brand_campaign_pitches p INNER JOIN campaigns c ON p.campaign_id = c.id SET p.quote_inr = c.budget_per_talent WHERE (p.quote_inr IS NULL OR p.quote_inr <= 0) AND c.budget_per_talent IS NOT NULL AND c.budget_per_talent > 0",
                "UPDATE slot_applications a INNER JOIN role_slots s ON a.slot_id = s.id SET a.proposed_quote_inr = s.rate_inr WHERE (a.proposed_quote_inr IS NULL OR a.proposed_quote_inr <= 0) AND s.rate_inr IS NOT NULL AND s.rate_inr > 0",
                "UPDATE hire_requests SET status = 'COMPLETED' WHERE status <> 'COMPLETED' AND workflow_state_json IS NOT NULL AND (REPLACE(UPPER(workflow_state_json),' ','') LIKE '%\"PAYOUTRELEASED\":TRUE%' OR REPLACE(UPPER(workflow_state_json),' ','') LIKE '%\"PAYMENTSTATUS\":\"RELEASED\"%' OR REPLACE(UPPER(workflow_state_json),' ','') LIKE '%\"PAYMENTSTATUS\":\"PAID\"%' OR (UPPER(payment_structure) = 'PRODUCT_BARTER' AND REPLACE(UPPER(workflow_state_json),' ','') LIKE '%\"DRAFTSTATUS\":\"APPROVED\"%'))"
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
