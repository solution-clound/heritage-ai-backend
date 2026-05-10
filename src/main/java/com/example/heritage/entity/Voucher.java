package com.example.heritage.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 优惠券表
 * discount_type: 1=满减券  2=折扣券
 * type: 1=普通优惠券  2=秒杀优惠券
 */
@Data
@TableName("tb_voucher")
public class Voucher implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属商户ID */
    private Long shopId;

    /** 优惠券标题 */
    private String title;

    /** 副标题 */
    private String subTitle;

    /** 使用规则 */
    private String rules;

    /** 购买金额（0=免费领取） */
    private BigDecimal payValue;

    /** 抵扣金额 */
    private BigDecimal actualValue;

    /** 优惠类型：1=满减券 2=折扣券 */
    private Integer discountType;

    /** 满减门槛金额（满N元可用，折扣券填0） */
    private BigDecimal meetAmount;

    /** 优惠金额（满减：减N元；折扣：打N折，如8.5表示85折） */
    private BigDecimal discount;

    /** 优惠券类型：1=普通券 2=秒杀券 */
    private Integer type;

    /** 状态：1=正常 0=下架 */
    private Integer status;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    // ------ 以下为秒杀券专属，关联 tb_seckill_voucher ------
    /** 库存（秒杀券使用，标注非数据库字段） */
    @TableField(exist = false)
    private Integer stock;

    /** 秒杀开始时间 */
    @TableField(exist = false)
    private LocalDateTime beginTime;

    /** 秒杀结束时间 */
    @TableField(exist = false)
    private LocalDateTime endTime;
}
