package org.example.life_map.service;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.model.ObjectMetadata;
import com.aliyun.oss.model.PutObjectRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;

@Service
public class OssStorageService {

    @Value("${aliyun.oss.endpoint}")
    private String endpoint;

    @Value("${aliyun.oss.accessKeyId}")
    private String accessKeyId;

    @Value("${aliyun.oss.accessKeySecret}")
    private String accessKeySecret;

    @Value("${aliyun.oss.bucketName}")
    private String bucketName;

    private OSS getOssClient() {
        return new OSSClientBuilder().build(endpoint, accessKeyId, accessKeySecret);
    }

    /**
     * 上传文件到OSS
     */
    public String uploadFile(MultipartFile file, String province) throws IOException {
        String originalFilename = file.getOriginalFilename();
        String fileExtension = originalFilename.substring(originalFilename.lastIndexOf("."));
        String fileName = "life-map/" + province + "/" + UUID.randomUUID().toString() + fileExtension;

        OSS ossClient = getOssClient();
        try {
            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentType(file.getContentType());
            metadata.setContentLength(file.getSize());

            PutObjectRequest putObjectRequest = new PutObjectRequest(bucketName, fileName, file.getInputStream(), metadata);
            ossClient.putObject(putObjectRequest);

            return "https://" + bucketName + "." + endpoint + "/" + fileName;
        } finally {
            ossClient.shutdown();
        }
    }

    /**
     * 保存省份留言
     */
    public void saveProvinceMessage(String province, String message, String imageUrl) {
        String key = "life-map/messages/" + province + "/" + System.currentTimeMillis() + ".json";
        
        Map<String, Object> data = new HashMap<>();
        data.put("province", province);
        data.put("message", message);
        data.put("imageUrl", imageUrl);
        data.put("timestamp", System.currentTimeMillis());
        data.put("date", new Date().toString());

        OSS ossClient = getOssClient();
        try {
            String jsonData = convertMapToJson(data);
            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentType("application/json");
            metadata.setContentLength(jsonData.getBytes().length);

            PutObjectRequest putObjectRequest = new PutObjectRequest(bucketName, key, 
                    new java.io.ByteArrayInputStream(jsonData.getBytes()), metadata);
            ossClient.putObject(putObjectRequest);
        } finally {
            ossClient.shutdown();
        }
    }

    /**
     * 获取省份的所有留言
     */
    public List<Map<String, Object>> getProvinceMessages(String province) {
        List<Map<String, Object>> messages = new ArrayList<>();
        String prefix = "life-map/messages/" + province + "/";
        
        OSS ossClient = getOssClient();
        try {
            com.aliyun.oss.model.ListObjectsRequest listObjectsRequest = 
                    new com.aliyun.oss.model.ListObjectsRequest(bucketName);
            listObjectsRequest.setPrefix(prefix);
            
            com.aliyun.oss.model.ObjectListing listing = ossClient.listObjects(listObjectsRequest);
            
            for (com.aliyun.oss.model.OSSObjectSummary objectSummary : listing.getObjectSummaries()) {
                try {
                    String content = new String(ossClient.getObject(bucketName, objectSummary.getKey()).getObjectContent().readAllBytes());
                    messages.add(parseJsonToMap(content));
                } catch (Exception e) {
                    // 跳过解析失败的文件
                }
            }
            
            // 按时间戳升序排序（最新消息在最后）
            messages.sort((a, b) -> {
                Object timestampA = a.get("timestamp");
                Object timestampB = b.get("timestamp");

                long timeA = 0, timeB = 0;

                if (timestampA instanceof Long) {
                    timeA = (Long) timestampA;
                } else if (timestampA instanceof String) {
                    try {
                        timeA = Long.parseLong((String) timestampA);
                    } catch (NumberFormatException e) {
                        timeA = 0;
                    }
                }

                if (timestampB instanceof Long) {
                    timeB = (Long) timestampB;
                } else if (timestampB instanceof String) {
                    try {
                        timeB = Long.parseLong((String) timestampB);
                    } catch (NumberFormatException e) {
                        timeB = 0;
                    }
                }

                return Long.compare(timeA, timeB); // 升序排序，最新消息在最后
            });
            return messages;
            
        } finally {
            ossClient.shutdown();
        }
    }

    /**
     * 获取所有省份的最新留言
     */
    public Map<String, Map<String, Object>> getAllProvincesLatest() {
        Map<String, Map<String, Object>> latestMessages = new HashMap<>();
        String prefix = "life-map/messages/";
        
        OSS ossClient = getOssClient();
        try {
            com.aliyun.oss.model.ListObjectsRequest listObjectsRequest = 
                    new com.aliyun.oss.model.ListObjectsRequest(bucketName);
            listObjectsRequest.setPrefix(prefix);
            
            com.aliyun.oss.model.ObjectListing listing = ossClient.listObjects(listObjectsRequest);
            
            for (com.aliyun.oss.model.OSSObjectSummary objectSummary : listing.getObjectSummaries()) {
                try {
                    String key = objectSummary.getKey();
                    if (key.matches(".*\\.json$")) {
                        String province = key.split("/")[2];
                        String content = new String(ossClient.getObject(bucketName, key).getObjectContent().readAllBytes());
                        Map<String, Object> message = parseJsonToMap(content);
                        
                        if (!latestMessages.containsKey(province) ||
                            compareTimestamp(message.get("timestamp"), latestMessages.get(province).get("timestamp")) > 0) {
                            latestMessages.put(province, message);
                        }
                    }
                } catch (Exception e) {
                    // 跳过解析失败的文件
                }
            }
            
            return latestMessages;
            
        } finally {
            ossClient.shutdown();
        }
    }

    private String convertMapToJson(Map<String, Object> map) {
        StringBuilder json = new StringBuilder();
        json.append("{");
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            if (json.length() > 1) json.append(",");
            json.append("\"").append(entry.getKey()).append("\":");
            Object value = entry.getValue();
            if (value instanceof String) {
                json.append("\"").append(value.toString().replace("\"", "\\\"")).append("\"");
            } else {
                json.append(value);
            }
        }
        json.append("}");
        return json.toString();
    }

    private Map<String, Object> parseJsonToMap(String json) {
        Map<String, Object> map = new HashMap<>();
        json = json.trim();
        if (json.startsWith("{") && json.endsWith("}")) {
            json = json.substring(1, json.length() - 1);

            // 更好的JSON解析方式，处理包含逗号的字符串值
            StringBuilder currentPair = new StringBuilder();
            boolean inQuotes = false;
            boolean escapeNext = false;

            for (int i = 0; i < json.length(); i++) {
                char c = json.charAt(i);

                if (escapeNext) {
                    currentPair.append(c);
                    escapeNext = false;
                    continue;
                }

                if (c == '\\') {
                    escapeNext = true;
                    currentPair.append(c);
                    continue;
                }

                if (c == '"') {
                    inQuotes = !inQuotes;
                    currentPair.append(c);
                    continue;
                }

                if (c == ',' && !inQuotes) {
                    // 处理当前键值对
                    parseKeyValuePair(currentPair.toString(), map);
                    currentPair = new StringBuilder();
                } else {
                    currentPair.append(c);
                }
            }

            // 处理最后一个键值对
            if (currentPair.length() > 0) {
                parseKeyValuePair(currentPair.toString(), map);
            }
        }
        return map;
    }

    private long compareTimestamp(Object timestamp1, Object timestamp2) {
        long time1 = 0, time2 = 0;

        if (timestamp1 instanceof Long) {
            time1 = (Long) timestamp1;
        } else if (timestamp1 instanceof String) {
            try {
                time1 = Long.parseLong((String) timestamp1);
            } catch (NumberFormatException e) {
                time1 = 0;
            }
        }

        if (timestamp2 instanceof Long) {
            time2 = (Long) timestamp2;
        } else if (timestamp2 instanceof String) {
            try {
                time2 = Long.parseLong((String) timestamp2);
            } catch (NumberFormatException e) {
                time2 = 0;
            }
        }

        return time1 - time2;
    }

    private void parseKeyValuePair(String pair, Map<String, Object> map) {
        String[] keyValue = pair.split(":", 2);
        if (keyValue.length == 2) {
            String key = keyValue[0].trim().replace("\"", "");
            String value = keyValue[1].trim();

            if (value.startsWith("\"") && value.endsWith("\"")) {
                // 字符串值
                value = value.substring(1, value.length() - 1).replace("\\\"", "\"");
                map.put(key, value);
            } else {
                // 数字值
                try {
                    if (value.contains(".")) {
                        map.put(key, Double.parseDouble(value));
                    } else {
                        map.put(key, Long.parseLong(value));
                    }
                } catch (NumberFormatException e) {
                    // 如果不是数字，就当作字符串处理
                    map.put(key, value);
                }
            }
        }
    }
}