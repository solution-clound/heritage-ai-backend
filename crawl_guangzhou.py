# -*- coding: utf-8 -*-
"""
传承人数据爬虫
从中国非物质文化遗产网等抓取传承人信息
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

from urllib.request import urlopen, Request
from urllib.parse import urlencode, quote

HEADERS_POOL = [
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:121.0) Gecko/20100101 Firefox/121.0",
    "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
]

BASE_URL = "https://ich.ncha.gov.cn"
INHERITOR_URL = BASE_URL + "/search/inheritor"

OUTPUT_DIR = os.path.join(os.path.dirname(__file__), 'crawl_data')
os.makedirs(OUTPUT_DIR, exist_ok=True)


def get_headers():
    return {
        "User-Agent": random.choice(HEADERS_POOL),
        "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        "Accept-Language": "zh-CN,zh;q=0.9",
        "Referer": BASE_URL,
    }


def fetch_page(url, max_retries=3):
    for attempt in range(max_retries):
        try:
            req = Request(url, headers=get_headers())
            resp = urlopen(req, timeout=15)
            return resp.read().decode('utf-8', errors='replace')
        except Exception as e:
            print("  请求失败 [%d/%d]: %s" % (attempt + 1, max_retries, e))
            time.sleep(random.uniform(2, 5))
    return None


def parse_inheritor_list(html):
    """解析传承人列表页"""
    inheritors = []
    try:
        soup = BeautifulSoup(html, 'lxml')
        cards = soup.select('.item, .list-item, tr.item, .person-item')
        for card in cards:
            item = {}
            name_elem = (card.select_one('a.name, .name, td a, h3')
                          or card.select_one('a'))
            if name_elem:
                item['name'] = name_elem.get_text(strip=True)
                item['url'] = name_elem.get('href', '')

            title_elem = (card.select_one('.title, .level, .honor')
                           or card.select_one('td:nth-child(2)'))
            if title_elem:
                item['title'] = title_elem.get_text(strip=True)

            region_elem = (card.select_one('.region, .area')
                            or card.select_one('td:nth-child(3)'))
            if region_elem:
                item['region'] = region_elem.get_text(strip=True)

            if item.get('name'):
                inheritors.append(item)
    except Exception as e:
        print("  解析失败: %s" % e)
    return inheritors


def crawl_inheritor_pages(keyword="", page_count=3):
    """抓取传承人列表"""
    all_inheritors = []
    print("[传承人] 开始抓取: keyword=%s, pages=%d" % (keyword, page_count))

    for page in range(1, page_count + 1):
        params = urlencode({
            'keyword': keyword,
            'page': page,
            'size': 20,
        })
        url = INHERITOR_URL + '?' + params
        print("  第 %d/%d 页..." % (page, page_count))

        html = fetch_page(url)
        if html:
            items = parse_inheritor_list(html)
            print("    提取 %d 条" % len(items))
            all_inheritors.extend(items)

        time.sleep(random.uniform(2, 4))

    return all_inheritors


def save_sql(items, filename):
    """生成传承人 SQL"""
    output_path = os.path.join(OUTPUT_DIR, filename)
    lines = [
        "-- 传承人数据 by 爬虫 %s" % datetime.now().strftime('%Y-%m-%d'),
        "-- 共 %d 条\n" % len(items),
    ]

    for i, item in enumerate(items):
        name = item.get('name', '').replace('"', '\\"').replace("'", "\\'")
        title = item.get('title', '').replace('"', '\\"').replace("'", "\\'")
        region = item.get('region', '').replace('"', '\\"').replace("'", "\\'")
        bio = item.get('bio', '').replace('"', '\\"').replace("'", "\\'")
        if not name:
            continue

        item_id = "INH-AUTO-%04d" % (i + 1)
        now = datetime.now().strftime('%Y-%m-%d %H:%M:%S')

        sql = (
            "INSERT INTO inheritor (id, name, title, region, bio, create_time, update_time) "
            "VALUES ('%(id)s', '%(name)s', '%(title)s', '%(region)s', '%(bio)s', '%(now)s', '%(now)s');"
        ) % {'id': item_id, 'name': name, 'title': title, 'region': region, 'bio': bio[:500], 'now': now}
        lines.append(sql)

    with open(output_path, 'w', encoding='utf-8') as f:
        f.write('\n'.join(lines))

    print("  SQL已生成: %s (%d 条)" % (output_path, len(items)))


def main():
    print("=" * 60)
    print("[传承人数据采集]")
    print("=" * 60)

    # 按关键词分类抓取
    keywords = ["苏绣", "粤剧", "广彩", "皮影", "古琴"]
    all_data = []

    for kw in keywords:
        items = crawl_inheritor_pages(keyword=kw, page_count=2)
        for item in items:
            item['keyword'] = kw
        all_data.extend(items)

        print("  等待 5 秒...")
        time.sleep(random.uniform(5, 8))

    # 保存JSON
    json_path = os.path.join(OUTPUT_DIR, 'inheritors_raw.json')
    with open(json_path, 'w', encoding='utf-8') as f:
        json.dump(all_data, f, ensure_ascii=False, indent=2)

    # 生成SQL
    save_sql(all_data, 'inheritors.sql')

    print("\n完成！共 %d 条传承人数据" % len(all_data))


if __name__ == '__main__':
    main()
