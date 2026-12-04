package com.the.pet.service;

import com.oracle.bmc.auth.ConfigFileAuthenticationDetailsProvider;
import com.oracle.bmc.objectstorage.ObjectStorageClient;
import com.oracle.bmc.objectstorage.requests.PutObjectRequest;
import com.oracle.bmc.objectstorage.responses.PutObjectResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Slf4j
@Service
public class ObjectStorageService {

    @Value("${oracle.oci.config.path}")
    private String configFilePath;

    @Value("${oracle.oci.config.profile}")
    private String profile;

    @Value("${oracle.object-storage.namespace}")
    private String namespaceName;

    @Value("${oracle.object-storage.bucket-name}")
    private String bucketName;

    public void uploadPhoto(String filePath, String objectName) throws Exception {
        uploadPhoto(filePath, objectName, null);
    }

    /**
     * 사진 업로드. 업로드가 끝나면 클라이언트 연결을 닫는다.
     * (예전 코드는 업로드할 때마다 연결이 열린 채로 남아 메모리를 차지했음)
     */
    public void uploadPhoto(String filePath, String objectName, String contentType) throws Exception {
        ConfigFileAuthenticationDetailsProvider provider = new ConfigFileAuthenticationDetailsProvider(configFilePath, profile);
        Path path = Paths.get(filePath);
        long size = Files.size(path);

        try (ObjectStorageClient client = new ObjectStorageClient(provider);
             InputStream in = Files.newInputStream(path)) {

            PutObjectRequest.Builder req = PutObjectRequest.builder()
                    .bucketName(bucketName)
                    .namespaceName(namespaceName)
                    .objectName(objectName)
                    .putObjectBody(in)
                    .contentLength(size);
            // 브라우저에서 사진이 다운로드되지 않고 바로 보이도록 형식 지정
            if (contentType != null && contentType.startsWith("image/")) {
                req.contentType(contentType);
            }
            PutObjectResponse response = client.putObject(req.build());
            log.info("사진 업로드 완료: {} (etag {})", objectName, response.getETag());
        }
    }
}
