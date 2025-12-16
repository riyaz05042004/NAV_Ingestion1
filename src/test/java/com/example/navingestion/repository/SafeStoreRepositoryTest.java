package com.example.navingestion.repository;

import com.example.navingestion.entity.SafeStore;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class SafeStoreRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private SafeStoreRepository safeStoreRepository;

    @Test
    void testExistsByS3Key_WhenExists() {
        // Given
        SafeStore safeStore = new SafeStore();
        safeStore.setS3Key("test-key");
        safeStore.setData("test-data");
        safeStore.setCreatedAt(LocalDateTime.now());
        entityManager.persistAndFlush(safeStore);

        // When
        boolean exists = safeStoreRepository.existsByS3Key("test-key");

        // Then
        assertThat(exists).isTrue();
    }

    @Test
    void testExistsByS3Key_WhenNotExists() {
        // When
        boolean exists = safeStoreRepository.existsByS3Key("non-existent-key");

        // Then
        assertThat(exists).isFalse();
    }
}