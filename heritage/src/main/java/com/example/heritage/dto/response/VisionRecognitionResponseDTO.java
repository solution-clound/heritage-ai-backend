package com.example.heritage.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VisionRecognitionResponseDTO {
    /** 非遗项目名称 */
    private String heritageName;
    /** 工艺品名称 */
    private String craftName;
    /** 工艺特点描述 */
    private String features;
    /** 产地/流派 */
    private String origin;
    /** 详细解说 */
    private String description;
    /** 识别置信度 */
    private Double confidence;
}
