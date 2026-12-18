package com.assethawk.backend.repository;

import com.assethawk.backend.entity.Asset;
import com.assethawk.backend.entity.AssetStatus;
import com.assethawk.backend.entity.Category;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class AssetRepositoryTest {
    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16.4-alpine");

    @Autowired
    private AssetRepository assetRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void shouldSaveAndFindAssetWithGeneratedIdAndTimestamp() {
        Category category = createAndSaveCategory("laptops");

        Asset asset = createAsset("ThinkPad T14", "SN-001", AssetStatus.AVAILABLE, category);
        Asset savedAsset = assetRepository.saveAndFlush(asset);

        entityManager.clear(); // Cache leeren, um echtes SQL-SELECT zu erzwingen
        Optional<Asset> foundAsset = assetRepository.findById(savedAsset.getId());

        assertThat(foundAsset).isPresent();
        Asset loadedAsset = foundAsset.orElseThrow();
        assertThat(loadedAsset.getId()).isNotNull();
        assertThat(loadedAsset.getCreatedAt()).isNotNull();
        assertThat(loadedAsset.getName()).isEqualTo("ThinkPad T14");
        assertThat(loadedAsset.getSerialNumber()).isEqualTo("SN-001");
        assertThat(loadedAsset.getStatus()).isEqualTo(AssetStatus.AVAILABLE);
        assertThat(loadedAsset.getCategory().getId()).isEqualTo(category.getId());
    }

    @Test
    void shouldRejectDuplicateSerialNumber() {
        Category category = createAndSaveCategory("PC");
        Asset asset = createAsset("LG L14", "SN-DUPLICATE", AssetStatus.AVAILABLE, category);
        assetRepository.saveAndFlush(asset);

        Asset duplicateAsset = createAsset("Dell XPS 15", "SN-DUPLICATE", AssetStatus.MAINTENANCE, category);
        assertThatThrownBy(() -> assetRepository.saveAndFlush(duplicateAsset))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldAllowMultipleAssetsWithSameNameAndDifferentSerialNumbers() {
        Category category = createAndSaveCategory("Mobile Phone");

        Asset asset1 = createAsset("iPhone 14", "SN-IPHONE-001", AssetStatus.AVAILABLE, category);
        assetRepository.saveAndFlush(asset1);

        Asset asset2 = createAsset("iPhone 14", "SN-IPHONE-002", AssetStatus.AVAILABLE, category);
        assetRepository.saveAndFlush(asset2);
        
        assertThat(assetRepository.count()).isEqualTo(2);
    }

    private Asset createAsset(String name, String serialNumber, AssetStatus status, Category category) {
        Asset asset = new Asset();
        asset.setName(name);
        asset.setSerialNumber(serialNumber);
        asset.setStatus(status);
        asset.setCategory(category);
        return asset;
    }

    private Category createAndSaveCategory(String name) {
        Category category = new Category();
        category.setName(name);
        return categoryRepository.saveAndFlush(category);
    }
}
