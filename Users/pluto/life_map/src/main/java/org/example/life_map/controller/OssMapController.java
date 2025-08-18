package org.example.life_map.controller;

import org.example.life_map.service.OssStorageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/oss")
@CrossOrigin(origins = "*")
public class OssMapController {

    @Autowired
    private OssStorageService ossStorageService;

    /**
     * 上传文件并保存留言
     */
    @PostMapping("/upload")
    public ResponseEntity<Map<String, Object>> uploadFile(
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam("province") String province,
            @RequestParam("message") String message) {
        
        Map<String, Object> response = new HashMap<>();
        
        try {
            String imageUrl = null;
            
            // 如果有文件，上传到OSS
            if (file != null && !file.isEmpty()) {
                imageUrl = ossStorageService.uploadFile(file, province);
            }
            
            // 保存留言信息到OSS
            ossStorageService.saveProvinceMessage(province, message, imageUrl);
            
            response.put("success", true);
            response.put("imageUrl", imageUrl);
            response.put("message", "提交成功");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", "提交失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 获取省份的所有留言
     */
    @GetMapping("/messages/{province}")
    public ResponseEntity<Map<String, Object>> getProvinceMessages(@PathVariable String province) {
        Map<String, Object> response = new HashMap<>();
        
        try {
            List<Map<String, Object>> messages = ossStorageService.getProvinceMessages(province);
            
            response.put("success", true);
            response.put("messages", messages);
            response.put("count", messages.size());
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", "获取数据失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 获取所有省份的最新留言
     */
    @GetMapping("/latest")
    public ResponseEntity<Map<String, Object>> getAllLatestMessages() {
        Map<String, Object> response = new HashMap<>();
        
        try {
            Map<String, Map<String, Object>> latestMessages = ossStorageService.getAllProvincesLatest();
            
            response.put("success", true);
            response.put("messages", latestMessages);
            response.put("count", latestMessages.size());
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", "获取数据失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 获取省份统计信息
     */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats() {
        Map<String, Object> response = new HashMap<>();
        
        try {
            Map<String, Map<String, Object>> allMessages = ossStorageService.getAllProvincesLatest();
            
            int totalMessages = 0;
            for (Map<String, Object> message : allMessages.values()) {
                List<Map<String, Object>> provinceMessages = ossStorageService.getProvinceMessages(
                    (String) message.get("province")
                );
                totalMessages += provinceMessages.size();
            }

            response.put("success", true);
            response.put("totalProvinces", allMessages.size());
            response.put("totalMessages", totalMessages);
            response.put("provinces", allMessages.keySet());
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", "获取统计失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 获取各省份留言数量统计
     */
    @GetMapping("/counts")
    public ResponseEntity<Map<String, Object>> getProvinceCounts() {
        Map<String, Object> response = new HashMap<>();

        try {
            Map<String, Map<String, Object>> allMessages = ossStorageService.getAllProvincesLatest();
            Map<String, Integer> provinceCounts = new HashMap<>();

            for (String province : allMessages.keySet()) {
                List<Map<String, Object>> provinceMessages = ossStorageService.getProvinceMessages(province);
                provinceCounts.put(province, provinceMessages.size());
            }

            response.put("success", true);
            response.put("counts", provinceCounts);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            response.put("success", false);
            response.put("message", "获取统计失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }
}