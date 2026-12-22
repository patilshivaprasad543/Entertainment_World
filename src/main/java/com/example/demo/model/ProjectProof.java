package com.example.demo.model;

import jakarta.persistence.*;

@Entity
@Table(name = "ph_project_proofs", indexes = {
        @Index(name = "idx_phpp_ph", columnList = "production_house_id")
})
public class ProjectProof {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "production_house_id", nullable = false)
    private ProductionHouse productionHouse;

    @Column(nullable = false, length = 180)
    private String projectName;

    @Column(nullable = false, length = 60)
    private String projectType; // Film, Web Series, Ad, Music Video

    @Column(nullable = false)
    private Integer releaseYear;

    @Column(nullable = false, length = 160)
    private String roleDescription;

    @Column(nullable = false, length = 500)
    private String projectLink;

    @Column(length = 500)
    private String posterOrImdbLink;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public ProductionHouse getProductionHouse() { return productionHouse; }
    public void setProductionHouse(ProductionHouse productionHouse) { this.productionHouse = productionHouse; }

    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }

    public String getProjectType() { return projectType; }
    public void setProjectType(String projectType) { this.projectType = projectType; }

    public Integer getReleaseYear() { return releaseYear; }
    public void setReleaseYear(Integer releaseYear) { this.releaseYear = releaseYear; }

    public String getRoleDescription() { return roleDescription; }
    public void setRoleDescription(String roleDescription) { this.roleDescription = roleDescription; }

    public String getProjectLink() { return projectLink; }
    public void setProjectLink(String projectLink) { this.projectLink = projectLink; }

    public String getPosterOrImdbLink() { return posterOrImdbLink; }
    public void setPosterOrImdbLink(String posterOrImdbLink) { this.posterOrImdbLink = posterOrImdbLink; }
}
