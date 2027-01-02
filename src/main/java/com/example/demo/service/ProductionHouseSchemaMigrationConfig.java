package com.example.demo.service;

import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Ensures pre-existing MySQL fundraising tables allow NULL casting_company_id / company_id / project_id
 * when Production House entities own fundraising records.
 */
@Component
public class ProductionHouseSchemaMigrationConfig implements SmartInitializingSingleton {

    private final JdbcTemplate jdbcTemplate;

    public ProductionHouseSchemaMigrationConfig(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void afterSingletonsInstantiated() {
        List<String> statements = List.of(
                "ALTER TABLE casting_pitch_profiles MODIFY COLUMN casting_company_id BIGINT NULL",
                "ALTER TABLE casting_pitch_profiles MODIFY COLUMN project_id BIGINT NULL",
                "ALTER TABLE fundraising_requests MODIFY COLUMN company_id BIGINT NULL",
                "ALTER TABLE fundraising_requests MODIFY COLUMN project_id BIGINT NULL",
                "ALTER TABLE investment_requests MODIFY COLUMN casting_company_id BIGINT NULL",
                "ALTER TABLE investment_requests MODIFY COLUMN project_id BIGINT NULL",
                "ALTER TABLE investment_deals MODIFY COLUMN casting_company_id BIGINT NULL",
                "ALTER TABLE investment_deals MODIFY COLUMN project_id BIGINT NULL",
                "ALTER TABLE investment_transactions MODIFY COLUMN casting_company_id BIGINT NULL",
                "ALTER TABLE investment_transactions MODIFY COLUMN project_id BIGINT NULL",
                "ALTER TABLE investment_payout_ledgers MODIFY COLUMN casting_company_id BIGINT NULL",
                "ALTER TABLE investment_payout_ledgers MODIFY COLUMN project_id BIGINT NULL",
                "ALTER TABLE production_coordination_requests MODIFY COLUMN company_id BIGINT NULL",
                "ALTER TABLE production_coordination_requests MODIFY COLUMN project_id BIGINT NULL",
                "UPDATE production_coordination_requests SET requester_role = 'CASTING' WHERE requester_role IS NULL OR requester_role = ''",
                "UPDATE category_vendor_bookings b SET requesting_module = (SELECT CAST(u.role AS CHAR(40)) FROM user_accounts u WHERE u.id = b.organizer_account_id) WHERE (b.requesting_module IS NULL OR b.requesting_module = '') AND b.organizer_account_id IS NOT NULL",
                "UPDATE category_vendor_quotations q SET requesting_module = (SELECT CAST(u.role AS CHAR(40)) FROM user_accounts u WHERE u.id = q.organizer_id) WHERE (q.requesting_module IS NULL OR q.requesting_module = '') AND q.organizer_id IS NOT NULL",
                "UPDATE venue_enquiries e SET requesting_module = (SELECT CAST(u.role AS CHAR(40)) FROM user_accounts u WHERE u.id = e.requester_account_id) WHERE (e.requesting_module IS NULL OR e.requesting_module = '') AND e.requester_account_id IS NOT NULL",
                "ALTER TABLE production_houses ADD COLUMN is_main_production_house BIT(1) NOT NULL DEFAULT 0",
                "ALTER TABLE production_houses ADD COLUMN main_ph_singleton_key INT NULL UNIQUE"
        );
        for (String sql : statements) {
            try {
                jdbcTemplate.execute(sql);
            } catch (Exception ignored) {
                // Non-MySQL dialect or column/table not yet created by Hibernate
            }
        }
    }
}
