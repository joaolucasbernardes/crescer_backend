package br.com.crescer.backend.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuração do storage S3-compatível dos anexos clínicos (RustFS em dev). Credenciais e endpoint
 * vêm do ambiente; nada é versionado (P-04).
 */
@ConfigurationProperties(prefix = "crescer.storage")
public class StorageProperties {

  private String bucket = "crescer";
  private String endpoint = "http://localhost:9000";
  private String region = "us-east-1";
  private String accessKey = "";
  private String secretKey = "";

  /** Storage self-hosted exige acesso por caminho (path-style), não por subdomínio de bucket. */
  private boolean pathStyle = true;

  public String getBucket() {
    return bucket;
  }

  public void setBucket(String bucket) {
    this.bucket = bucket;
  }

  public String getEndpoint() {
    return endpoint;
  }

  public void setEndpoint(String endpoint) {
    this.endpoint = endpoint;
  }

  public String getRegion() {
    return region;
  }

  public void setRegion(String region) {
    this.region = region;
  }

  public String getAccessKey() {
    return accessKey;
  }

  public void setAccessKey(String accessKey) {
    this.accessKey = accessKey;
  }

  public String getSecretKey() {
    return secretKey;
  }

  public void setSecretKey(String secretKey) {
    this.secretKey = secretKey;
  }

  public boolean isPathStyle() {
    return pathStyle;
  }

  public void setPathStyle(boolean pathStyle) {
    this.pathStyle = pathStyle;
  }
}
