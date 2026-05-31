package dev.omatheusmesmo;

import io.quarkus.test.junit.QuarkusTest;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;

import software.amazon.awssdk.services.s3.S3Client;

import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class DevServicesInitScriptsTest {

    @Inject
    S3Client s3;

    @Test
    void initScriptShouldHaveCreatedBucket() {
        boolean exists = s3.listBuckets().buckets().stream()
                .anyMatch(b -> b.name().equals("init-bucket"));

        assertTrue(exists, "bucket created by the Floci init script should exist");
    }
}
