package br.com.crescer.backend.storage;

import java.io.InputStream;
import java.net.URI;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/** Implementação do {@link ObjectStorage} sobre um bucket S3-compatível, via AWS SDK v2. */
@Component
@EnableConfigurationProperties(StorageProperties.class)
public class S3ObjectStorage implements ObjectStorage {

  private final S3Client client;
  private final String bucket;

  public S3ObjectStorage(S3Client client, StorageProperties properties) {
    this.client = client;
    this.bucket = properties.getBucket();
  }

  @Bean
  static S3Client s3Client(StorageProperties properties) {
    return S3Client.builder()
        .endpointOverride(URI.create(properties.getEndpoint()))
        .region(Region.of(properties.getRegion()))
        .credentialsProvider(
            StaticCredentialsProvider.create(
                AwsBasicCredentials.create(properties.getAccessKey(), properties.getSecretKey())))
        .forcePathStyle(properties.isPathStyle())
        .build();
  }

  @Override
  public void put(String key, byte[] content, String contentType) {
    client.putObject(
        PutObjectRequest.builder().bucket(bucket).key(key).contentType(contentType).build(),
        RequestBody.fromBytes(content));
  }

  @Override
  public void put(String key, InputStream content, long size, String contentType) {
    client.putObject(
        PutObjectRequest.builder().bucket(bucket).key(key).contentType(contentType).build(),
        RequestBody.fromInputStream(content, size));
  }

  @Override
  public StoredObject get(String key) {
    ResponseInputStream<GetObjectResponse> response =
        client.getObject(GetObjectRequest.builder().bucket(bucket).key(key).build());
    GetObjectResponse meta = response.response();
    return new StoredObject(response, meta.contentType(), meta.contentLength());
  }

  @Override
  public void delete(String key) {
    client.deleteObject(builder -> builder.bucket(bucket).key(key));
  }
}
