# -*- coding: utf-8 -*-
"""
中国非物质文化遗产网爬虫
URL: https://ich.ncha.gov.cn
抓取国家级/省级非遗项目目录
"""
from __future__ import print_function
import os
import sys
import time
import json
import random
import requests
from bs4 import BeautifulSoup
from datetime import datetime

# 兼容 Python 2/3
from urllib.request import urlopen, Request
from urllib.parse import urlencode, quote

# ============ 配置区 ============
HEADERS_POOL = [
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:121.0) Gecko/20100101 Firefox/121.0",
    "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Edge/120.0.0.0",
]

BASE_URL = "https://ich.ncha.gov.cn"
SEARCH_URL = BASE_URL + "/search/category"

OUTPUT_DIR = os.path.join(os.path.dirname(__file__), 'crawl_data')
os.makedirs(OUTPUT_DIR, exist_ok=True)

# ============ 工具函数 ============

def get_headers():
    return {
        "User-Agent": random.choice(HEADERS_POOL),
        "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        "Accept-Language": "zh-CN,zh;q=0.9,en;q=0.8",
        "Accept-Encoding": "gzip, deflate, br",
        "Connection": "keep-alive",
        "Referer": BASE_URL,
    }


def fetch_page(url, max_retries=3):
    """带重试的页面获取"""
    for attempt in range(max_retries):
        try:
            req = Request(url, headers=get_headers())
            response = urlopen(req, timeout=15)
            html = response.read().decode('utf-8', errors='replace')
            return html
        except Exception as e:
            print("  [%d/%d] 请求失败: %s" % (attempt + 1, max_retries, e))
            time.sleep(random.uniform(2, 5))
    return None


def parse_category_page(html):
    """解析分类列表页，提取项目信息"""
    items = []
    try:
        soup = BeautifulSoup(html, 'lxml')
        # 根据实际页面结构调整选择器
        # 这里用通用选择器，实际使用时需要根据页面结构调整
        cards = soup.select('.item, .list-item, tr.item, .heritage-item')
        for card in cards:
            try:
                item = {}
                # 提取名称
                name_elem = (card.select_one('a.title, .name, td a, h3, h4')
                             or card.select_one('a'))
                if name_elem:
                    item['title'] = name_elem.get_text(strip=True)
                    item['url'] = name_elem.get('href', '')

                # 提取类别
                category_elem = (card.select_one('.category, .type, td:nth-child(2)')
                                  or card.select_one('span'))
                if category_elem:
                    item['category'] = category_elem.get_text(strip=True)

                # 提取地区
                region_elem = (card.select_one('.region, .area, td:nth-child(3)')
                                or card.select_one('td:nth-child(3)'))
                if region_elem:
                    item['region'] = region_elem.get_text(strip=True)

                if item.get('title'):
                    items.append(item)
            except Exception:
                continue
    except Exception as e:
        print("  解析页面失败: %s" % e)
    return items


def crawl_category_pages(category_code, category_name, page_count=3):
    """
    抓取指定分类的若干页
    category_code: 非遗分类代码（如 "民俗" / "传统技艺"）
    """
    all_items = []
    print("\n[%s] 开始抓取分类: %s" % (datetime.now().strftime('%H:%M:%S'), category_name))

    for page in range(1, page_count + 1):
        # 构建搜索URL（根据实际API调整）
        params = urlencode({
            'category': category_code,
            'page': page,
            'size': 20,
        })
        url = SEARCH_URL + '?' + params
        print("  第 %d/%d 页: %s" % (page, page_count, url))

        html = fetch_page(url)
        if html:
            items = parse_category_page(html)
            print("    提取到 %d 条" % len(items))
            all_items.extend(items)
        else:
            print("    获取失败，跳过")

        # 间隔 2-4 秒
        time.sleep(random.uniform(2, 4))

    return all_items


def crawl_detail_page(item_url):
    """抓取单个项目的详情页"""
    if not item_url.startswith('http'):
        item_url = BASE_URL + item_url

    html = fetch_page(item_url)
    if not html:
        return {}

    soup = BeautifulSoup(html, 'lxml')
    detail = {}

    # 项目编号
    code_elem = soup.select_one('.code, #code, [class*=code]')
    if code_elem:
        detail['code'] = code_elem.get_text(strip=True)

    # 项目名称
    name_elem = (soup.select_one('h1, .title, .heritage-name')
                  or soup.select_one('h1.title'))
    if name_elem:
        detail['title'] = name_elem.get_text(strip=True)

    # 类别
    cat_elem = (soup.select_one('.category, [class*=type]')
                 or soup.select_one('td:contains("类别") + td'))
    if cat_elem:
        detail['category'] = cat_elem.get_text(strip=True)

    # 地区
    region_elem = (soup.select_one('.region, .area')
                    or soup.select_one('td:contains("地区") + td'))
    if region_elem:
        detail['region'] = region_elem.get_text(strip=True)

    # 简介
    summary_elem = (soup.select_one('.summary, .intro, .description')
                     or soup.select_one('p:has(> span:contains("简介"))'))
    if summary_elem:
        detail['summary'] = summary_elem.get_text(strip=True)

    # 详细介绍
    desc_elem = (soup.select_one('.detail, .content, #detail')
                   or soup.select_one('div[class*=content]'))
    if desc_elem:
        detail['description'] = desc_elem.get_text(strip=True)

    return detail


def save_to_json(items, filename):
    """保存为JSON文件"""
    filepath = os.path.join(OUTPUT_DIR, filename)
    with open(filepath, 'w', encoding='utf-8') as f:
        json.dump(items, f, ensure_ascii=False, indent=2)
    print("  已保存: %s (%d 条)" % (filepath, len(items)))


# ============ 主函数 ============

def main():
    print("=" * 60)
    print("[非遗数据采集] 中国非物质文化遗产网")
    print("=" * 60)

    # 非遗十大分类
    categories = [
        ("民间文学", "folk_literature"),
        ("传统音乐", "traditional_music"),
        ("传统舞蹈", "traditional_dance"),
        ("传统戏剧", "traditional_drama"),
        ("曲艺", "quyi"),
        ("传统体育、游艺与杂技", "traditional_sports"),
        ("传统美术", "traditional_art"),
        ("传统技艺", "traditional_craft"),
        ("传统医药", "traditional_medicine"),
        ("民俗", "folk_custom"),
    ]

    # 先测试抓取前2个分类，各2页
    results = {}
    for cat_name, cat_code in categories[:2]:
        items = crawl_category_pages(cat_code, cat_name, page_count=2)
        results[cat_name] = items

        # 每分类间隔 5-8 秒
        if cat_name != categories[-1][0]:
            gap = random.uniform(5, 8)
            print("  等待 %.1f 秒..." % gap)
            time.sleep(gap)

    # 保存结果
    all_items = []
    for cat_name, items in results.items():
        for item in items:
            item['category_raw'] = cat_name
        all_items.extend(items)

    save_to_json(all_items, 'heritage_items_raw.json')

    # 生成SQL
    generate_sql(all_items, 'heritage_items.sql')

    print("\n抓取完成！共 %d 条数据" % len(all_items))
    print("数据文件: %s" % OUTPUT_DIR)
    return results


# ============ SQL 生成 ============

def generate_sql(items, filename):
    """将抓取的数据生成为SQL INSERT语句"""
    output_path = os.path.join(OUTPUT_DIR, filename)
    os.makedirs(OUTPUT_DIR, exist_ok=True)

    lines = []
    lines.append("-- 非遗项目数据 by 爬虫 %s" % datetime.now().strftime('%Y-%m-%d'))
    lines.append("-- 共 %d 条\n" % len(items))

    count = 0
    for item in items:
        title = item.get('title', '').replace('"', '\\"').replace("'", "\\'")
        category = item.get('category', '').replace('"', '\\"').replace("'", "\\'")
        region = item.get('region', '').replace('"', '\\"').replace("'", "\\'")
        summary = item.get('summary', '').replace('"', '\\"').replace("'", "\\'")
        description = item.get('description', '').replace('"', '\\"').replace("'", "\\'")

        if not title:
            continue

        item_id = "HI-AUTO-%04d" % (count + 1)
        status = 2  # 已发布
        creator_id = 1
        now = datetime.now().strftime('%Y-%m-%d %H:%M:%S')

        sql = (
            "INSERT INTO heritage_item "
            "(id, title, category, region, summary, description, status, creator_id, publish_time, create_time, update_time) "
            "VALUES ("
            "'%(id)s', '%(title)s', '%(category)s', '%(region)s', '%(summary)s', '%(description)s', "
            "%(status)d, %(creator_id)d, '%(now)s', '%(now)s', '%(now)s'"
            ");"
        ) % {
            'id': item_id,
            'title': title,
            'category': category,
            'region': region,
            'summary': summary[:500] if summary else '',
            'description': description[:2000] if description else '',
            'status': status,
            'creator_id': creator_id,
            'now': now,
        }
        lines.append(sql)
        count += 1

    with open(output_path, 'w', encoding='utf-8') as f:
        f.write('\n'.join(lines))

    print("  SQL已生成: %s (%d 条)" % (output_path, count))


if __name__ == '__main__':
    main()
