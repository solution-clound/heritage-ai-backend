# -*- coding: utf-8 -*-
"""
更新 heritage_db.sql 中的日期为 2026 年
"""
import re
import os

sql_path = r'E:\BaiduNetdiskDownload\可用资料\完整代码\heritage_db.sql'
output_path = r'E:\BaiduNetdiskDownload\可用资料\完整代码\heritage_db_2026.sql'

with open(sql_path, 'r', encoding='utf-8') as f:
    content = f.read()

# 替换 2025 -> 2026（多种日期格式都处理）
updated = content.replace('/2025', '/2026')          # 6/10/2025 格式
updated = updated.replace('-2025-', '-2026-')       # 2025-10-10 格式
updated = updated.replace('2025-', '2026-')          # 2025-11-01 格式

# 写新文件
with open(output_path, 'w', encoding='utf-8') as f:
    f.write(updated)

# 统计
orig_count = content.count('2025')
new_count = updated.count('2026')
print('Replaced %d occurrences of 2025 -> 2026' % orig_count)
print('Output: %s' % output_path)
