package com.talentplatform.brand.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "brand_follows",
        uniqueConstraints = @UniqueConstraint(name = "uk_brand_follower_email", columnNames = {"brandEmail", "followerEmail"}),
        indexes = {
                @Index(name = "idx_bf_brand_email", columnList = "brandEmail"),
                @Index(name = "idx_bf_follower_email", columnList = "followerEmail")
        })
public class BrandFollow {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 180)
    private String brandCompanyName;

    @Column(nullable = false, length = 180)
    private String brandEmail;

    @Column(nullable = false, length = 180)
    private String followerName;

    @Column(nullable = false, length = 180)
    private String followerEmail;

    @Column(nullable = false, length = 50)
    private String followerRole;

    private LocalDateTime followedAt;

    public BrandFollow() {
    }

    public Long getId() { return id; }

    public String getBrandCompanyName() { return brandCompanyName; }
    public void setBrandCompanyName(String brandCompanyName) { this.brandCompanyName = brandCompanyName; }

    public String getBrandEmail() { return brandEmail; }
    public void setBrandEmail(String brandEmail) { this.brandEmail = brandEmail; }

    public String getFollowerName() { return followerName; }
    public void setFollowerName(String followerName) { this.followerName = followerName; }

    public String getFollowerEmail() { return followerEmail; }
    public void setFollowerEmail(String followerEmail) { this.followerEmail = followerEmail; }

    public String getFollowerRole() { return followerRole; }
    public void setFollowerRole(String followerRole) { this.followerRole = followerRole; }

    public LocalDateTime getFollowedAt() { return followedAt; }
    public void setFollowedAt(LocalDateTime followedAt) { this.followedAt = followedAt; }
}
