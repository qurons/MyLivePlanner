package uz.mylive.planner.files;

import org.junit.jupiter.api.Test;
import uz.mylive.planner.files.application.S3Presigner;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class S3PresignerTest {

    /** The worked example in the AWS docs ("Authenticating Requests: Using Query Parameters"). */
    @Test
    void matchesTheAwsPublishedExample() {
        S3Presigner p = new S3Presigner("AKIAIOSFODNN7EXAMPLE", "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY", "us-east-1");
        String url = p.presign("GET", "https://examplebucket.s3.amazonaws.com", "/test.txt", Map.of(),
                Instant.parse("2013-05-24T00:00:00Z"), 86400);
        assertThat(url).endsWith("X-Amz-Signature=aeeed9bbccd4d02ee5c0109b86d86835f995330da4c265957d157751f604d404");
        assertThat(url).startsWith("https://examplebucket.s3.amazonaws.com/test.txt?X-Amz-Algorithm=AWS4-HMAC-SHA256"
                + "&X-Amz-Credential=AKIAIOSFODNN7EXAMPLE%2F20130524%2Fus-east-1%2Fs3%2Faws4_request");
    }

    @Test
    void bindsContentTypeAndLengthIntoTheSignature() {
        S3Presigner p = new S3Presigner("ak", "sk", "us-east-1");
        Instant now = Instant.parse("2026-12-18T00:00:00Z");
        String a = p.presign("PUT", "http://localhost:9000", "/b/k.png", Map.of("content-type", "image/png", "content-length", "100"), now, 600);
        String b = p.presign("PUT", "http://localhost:9000", "/b/k.png", Map.of("content-type", "image/png", "content-length", "101"), now, 600);
        assertThat(a).contains("X-Amz-SignedHeaders=content-length%3Bcontent-type%3Bhost").contains("localhost:9000/b/k.png");
        assertThat(a).isNotEqualTo(b);
    }
}
