# -*- coding: utf-8 -*-
"""
Intent Classifier Training Script v2
Heritage AI - Improved with SVM + Larger Corpus
"""
from __future__ import print_function
import os, sys, io, pickle, json
sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8', errors='replace')

import jieba
import numpy as np
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.svm import SVC
from sklearn.naive_bayes import MultinomialNB
from sklearn.model_selection import train_test_split
from sklearn.metrics import (
    classification_report, confusion_matrix, precision_score,
    recall_score, f1_score, accuracy_score, ConfusionMatrixDisplay
)
from sklearn.pipeline import Pipeline
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt
import warnings
warnings.filterwarnings('ignore')

# ==================== EXPANDED CORPUS ====================
CORPUS = {
    "route_plan": [
        # 明确的旅游/路线类
        "广州周末怎么玩", "广州一日游推荐", "广州两天一夜去哪里", "周末去哪儿好玩",
        "广州旅游路线规划", "广州一日游怎么安排", "广州三日游攻略", "广州亲子游路线",
        "广州三日游最佳路线", "广州周末两日游推荐", "广州一日游打卡路线", "去哪儿玩比较好",
        "广州周边一日游", "广州两天怎么玩", "周末行程安排", "广州三日游安排",
        "广州情侣一日游路线", "广州自驾一日游推荐", "广州旅游必去路线", "周末去广州哪里好玩",
        "广州周末休闲游", "广州带老人一日游", "广州学生党一日游", "广州亲子周末游",
        "广州文艺一日游路线", "广州拍照打卡路线", "广州美食一日游", "广州历史一日游",
        "广州非遗一日游推荐", "广州周边两日游", "广州两日一夜游", "广州一日游去哪里",
        "广州周末去哪浪", "广州三日两夜游", "周末去广州玩什么", "广州游玩路线",
        "广州必玩景点路线", "广州深度游路线", "广州半日游推荐", "广州夜游路线",
        "广州周末自驾游", "广州周边周末游", "广州小众一日游", "广州周末亲子游推荐",
        "广州周末打卡好去处", "广州旅游路线推荐", "广州周末行程推荐", "广州一日游必去",
        "广州周末亲子游路线", "广州周末去哪", "广州游玩安排", "广州三日游推荐路线",
        "广州两日游攻略", "周末广州旅游", "广州三日游安排", "广州周末两日游攻略",
        "广州旅游必打卡", "广州亲子游玩攻略", "广州周末去哪玩", "广州一日游行程安排",
        "广州深度体验游", "广州周末游路线推荐", "广州周末去哪逛街", "广州适合带娃去的地方",
        "广州情侣游玩路线", "广州周末亲子活动推荐", "广州一日游打卡地点", "广州周末两日游安排"
    ],
    "activity": [
        # 明确的活动/展览/赛事
        "广州有什么活动", "最近有什么非遗活动", "正在进行的展览", "广州近期活动有哪些",
        "广州有什么演出", "最近有什么节日活动", "广州展览信息", "近期有什么赛事",
        "广州文化活动有哪些", "广州近期展览", "有什么好看的演出", "广州活动信息",
        "非遗体验活动", "广州周末活动", "广州近期活动预告", "正在进行的非遗活动",
        "广州有什么好玩的活动", "近期广州有什么展", "广州文化展演", "广州非遗体验活动",
        "广州民俗活动有哪些", "近期非遗展览", "广州非遗演出", "广州传统节日活动",
        "广州非遗体验课程活动", "广州创意市集活动", "广州手工艺活动", "广州非遗宣传展示活动",
        "广州文物展览活动", "广州非物质文化遗产活动", "广州社区文化活动", "广州免费活动",
        "广州近期文化展览", "广州有哪些艺术展", "广州非遗传承展示活动", "广州手工艺展览",
        "广州传统技艺展示", "广州文化馆活动", "广州博物馆近期展览", "广州非遗体验日活动",
        "广州非遗节活动", "广州文化遗产日活动", "广州民俗文化节", "广州艺术周活动",
        "广州创意设计周", "广州非遗嘉年华", "广州传统工艺博览会", "广州非遗展览预告"
    ],
    "course": [
        # 明确的课程/培训/学习
        "有什么课程可以学习", "苏绣课程有哪些", "广州非遗培训课程", "非遗学习班",
        "刺绣课程报名", "皮影戏体验课", "古琴培训课程", "茶艺课程哪里有",
        "广州非遗课程", "传统技艺培训班", "有没有体验课", "非遗教学课程",
        "广州非遗体验课", "传统手工艺课程", "苏绣培训哪里好", "蜡染体验课程",
        "广绣课程学习", "剪纸培训课程", "陶艺课程哪里有", "广州非遗体验学习",
        "古琴课程零基础", "香道培训课程", "花艺课程体验", "手工体验课程",
        "非遗技艺培训班", "广州非遗教学", "周末课程学习", "青少年非遗课程",
        "广州成人非遗课程", "非遗传承体验课", "传统工艺培训", "手工艺学习课程",
        "广州哪里有非遗课程", "刺绣入门课程", "皮影戏制作课程", "广彩艺术课程",
        "陶艺手工课程", "木雕工艺课程", "传统扎染课程", "刺绣技艺培训",
        "古琴入门课程", "茶艺师培训课程", "香道入门课程", "非遗手工艺培训班"
    ],
    "inheritor": [
        # 明确的传承人/大师查询
        "苏绣传承人有哪些", "广州非遗传承人", "找传承人", "苏绣大师",
        "皮影戏传承人", "古琴大师有哪些", "广州非遗大师", "著名传承人",
        "非遗传承人介绍", "优秀传承人", "苏绣大师是谁", "广彩传承人",
        "潮绣传承人", "砖雕大师", "木雕传承人", "粤剧大师",
        "广东非遗传承人名单", "非遗代表性传承人", "广州传承人有哪些", "知名非遗传承人",
        "苏绣国家级传承人", "广州非遗项目传承人", "传统技艺传承人", "手工艺传承人",
        "非遗传承人信息", "去哪里找传承人", "非遗大师联系方式", "传承人介绍",
        "非遗传承人故事", "传承人的作品", "传承人联系方式", "知名传承人推荐",
        "广州非遗传承人名单", "苏绣传承人介绍", "广彩大师有哪些", "粤剧传承人",
        "皮影戏传承人介绍", "潮绣大师", "广东木雕传承人", "广绣传承人介绍",
        "中国非遗传承人名单", "非遗传承人故事", "著名非遗大师", "非遗艺术家介绍"
    ],
    "product": [
        # 明确的商品/购买类
        "想买非遗周边", "有什么商品推荐", "广州非遗文创", "苏绣商品",
        "皮影戏周边", "广州非遗纪念品", "非遗手办", "广彩瓷器购买",
        "非遗文创产品", "哪里买非遗商品", "非遗伴手礼", "广州非遗文创店",
        "苏绣工艺品", "传统手工艺品购买", "非遗体验套装", "广绣礼品",
        "手工艺术品购买", "非遗DIY材料包", "广州非遗文创商品", "传统工艺纪念品",
        "皮影戏纪念品", "蜡染文创产品", "木雕摆件购买", "非遗主题文创",
        "广彩茶杯购买", "苏绣扇子", "非遗生活用品", "非遗装饰品",
        "广州非遗伴手礼推荐", "传统手艺文创", "非遗数字藏品", "非遗NFT",
        "非遗文创购买渠道", "广州非遗文创商店", "苏绣成品价格", "广彩瓷器价格",
        "皮影戏道具购买", "非遗手工礼物", "广州非遗纪念品商店", "传统工艺品代购"
    ],
    "heritage_knowledge": [
        # 明确的非遗知识/概念类（不能和activity/course/inheritor混淆）
        "广州非遗项目有哪些", "广彩是什么", "广东非遗代表性项目", "广州非遗目录",
        "苏绣有多少年历史", "非遗项目分类", "广州有哪些非遗", "非遗代表性项目目录",
        "广彩的特点", "苏绣和蜀绣的区别", "广东非遗有哪些", "非遗项目列表",
        "广州非物质文化遗产", "广彩的制作工艺", "苏绣的针法", "皮影戏的起源",
        "非物质文化遗产分类", "非遗项目标准", "国家级非遗项目", "省级非遗项目",
        "广州非遗项目名单", "非遗十大类别", "传统技艺非遗项目", "传统美术非遗",
        "传统医药非遗项目", "民间文学非遗项目", "民俗非遗项目", "传统体育非遗",
        "非物质文化遗产法", "非遗保护政策", "非遗申报条件", "非遗名录查询",
        "广彩的历史渊源", "苏绣的艺术特点", "皮影戏的艺术价值", "广东非遗地理分布",
        "非遗与民俗的区别", "非遗的传承方式", "非遗的分类体系", "中国非遗概况",
        "非遗生产性保护", "非遗数字化保护", "非遗保护意义", "非遗可持续发展"
    ],
    "chat": [
        # 明确的寒暄类（简短，无实质内容）
        "你好", "hi", "hello", "嗨", "在吗", "在吗呀",
        "你好呀", "hi你好", "你好啊", "在不在", "你好呀小助手",
        "拜拜", "再见", "晚安", "早上好", "下午好",
        "晚上好", "有空吗", "打扰一下", "你好哇", "你好哈",
        "嗨喽", "在嘛", "有空聊聊吗", "有空吗想聊聊", "下班了吗",
        "好久不见", "最近好吗", "一切顺利吗", "最近怎么样",
        "忙吗", "好久不见呀", "想你了", "你好呀朋友", "有空联系"
    ],
    "general": [
        # 明确的通用知识类（有实质内容但属于常识）
        "非遗是什么", "中国四大名绣是哪些", "苏绣是什么", "广彩是什么",
        "非遗有什么用", "为什么要保护非遗", "非遗和文物有什么区别", "什么是非遗",
        "非物质文化遗产定义", "中国有哪些非遗类别", "非遗的基本特征", "传统节日有哪些",
        "中国传统文化有哪些", "非遗申报流程", "非遗保护措施", "非遗传承的意义",
        "传统手工艺有哪些", "中国非遗数量", "非遗和传统文化区别", "非遗法保护对象",
        "二十四节气是哪些", "中国传统节日", "中国戏曲种类", "中国四大名绣",
        "苏绣发源地", "广彩起源于", "非遗数字化的意义", "非遗传承人条件",
        "非遗保护现状", "中国非遗世界遗产", "非遗体验经济", "非遗文创设计",
        "中国非遗之都", "广州非遗城市", "岭南文化特色", "广府文化是什么",
        "什么是非遗文化", "传统技艺有哪些", "民俗和非遗的关系", "非遗的分类标准"
    ]
}

# ==================== PREPROCESS ====================
STOPWORDS = {
    '的', '了', '和', '是', '有', '在', '我', '你', '他', '她',
    '它', '们', '这', '那', '就', '也', '都', '要', '会', '能',
    '什么', '怎么', '可以', '哪些', '哪里', '吗', '呢',
    '啊', '吧', '呀', '嘛', '哦', '嗯', '好', '个', '被', '把',
    '一个', '一下', '一些', '这个', '那个', '还', '很', '都'
}

def preprocess(text):
    words = jieba.cut(text, cut_all=False)
    return ' '.join([w for w in words if w.strip() and w not in STOPWORDS and len(w) > 1])


def main():
    print("=" * 60)
    print("[Heritage AI] Intent Classifier Training v2")
    print("=" * 60)

    texts, labels = [], []
    for label, samples in CORPUS.items():
        for text in samples:
            texts.append(preprocess(text))
            labels.append(label)

    label_names = sorted(set(labels))
    print("\n[DATASET]")
    print("  Total: %d samples, %d categories" % (len(texts), len(label_names)))
    counter = {l: 0 for l in label_names}
    for l in labels:
        counter[l] += 1
    for k in label_names:
        print("  %-22s: %d samples" % (k, counter[k]))

    X_train, X_test, y_train, y_test = train_test_split(
        texts, labels, test_size=0.2, random_state=42, stratify=labels
    )

    # TF-IDF
    print("\n[FEATURE] TF-IDF Vectorization")
    vectorizer = TfidfVectorizer(max_features=800, ngram_range=(1, 2), sublinear_tf=True)
    X_train_tfidf = vectorizer.fit_transform(X_train)
    X_test_tfidf = vectorizer.transform(X_test)
    print("  Dims: %d | Train: %d | Test: %d" % (
        X_train_tfidf.shape[1], X_train_tfidf.shape[0], X_test_tfidf.shape[0]))

    # ===== Model Comparison =====
    print("\n[MODEL COMPARE] NB vs SVM")
    models = {
        'Naive Bayes (alpha=0.1)': MultinomialNB(alpha=0.1),
        'SVM (linear, C=1.0)': SVC(kernel='linear', C=1.0, probability=True, random_state=42),
        'SVM (RBF, C=1.0)': SVC(kernel='rbf', C=1.0, probability=True, random_state=42),
    }

    best_name, best_clf, best_f1 = None, None, 0
    for name, clf in models.items():
        clf.fit(X_train_tfidf, y_train)
        y_pred = clf.predict(X_test_tfidf)
        f1 = f1_score(y_test, y_pred, average='weighted')
        acc = accuracy_score(y_test, y_pred)
        print("  %-25s | Acc: %.4f | F1: %.4f" % (name, acc, f1))
        if f1 > best_f1:
            best_f1 = f1
            best_name = name
            best_clf = clf

    print("\n  ==> BEST: %s (F1=%.4f)" % (best_name, best_f1))
    clf = best_clf

    # Final evaluation
    print("\n" + "=" * 60)
    print("[FINAL EVALUATION] Best Model: %s" % best_name)
    print("=" * 60)

    y_pred = clf.predict(X_test_tfidf)
    acc = accuracy_score(y_test, y_pred)
    prec = precision_score(y_test, y_pred, average='weighted')
    rec = recall_score(y_test, y_pred, average='weighted')
    f1 = f1_score(y_test, y_pred, average='weighted')
    f1_macro = f1_score(y_test, y_pred, average='macro')

    print("\n[GLOBAL METRICS]")
    print("  Accuracy:    %.4f  (%.1f%%)" % (acc, acc*100))
    print("  Precision:   %.4f" % prec)
    print("  Recall:      %.4f" % rec)
    print("  F1 (weighted): %.4f" % f1)
    print("  F1 (macro):    %.4f" % f1_macro)

    print("\n[PER-CLASS REPORT]")
    print(classification_report(y_test, y_pred, target_names=label_names, digits=4))

    # Confusion matrix
    cm = confusion_matrix(y_test, y_pred, labels=label_names)
    print("[CONFUSION MATRIX]")
    print("  Labels:", label_names)
    np.set_printoptions(threshold=100, linewidth=120)
    print(cm)

    # Plot
    fig, ax = plt.subplots(figsize=(12, 10))
    disp = ConfusionMatrixDisplay(confusion_matrix=cm, display_labels=label_names)
    disp.plot(ax=ax, cmap='Blues', values_format='d')
    ax.set_title('Heritage AI - Intent Classification Confusion Matrix\n(Best: %s, F1=%.4f)' % (best_name, f1), fontsize=13)
    plt.xticks(rotation=45, ha='right')
    plt.tight_layout()
    fig_path = os.path.join(os.path.dirname(__file__), 'confusion_matrix.png')
    plt.savefig(fig_path, dpi=150, bbox_inches='tight')
    print("\n[SAVED] %s" % fig_path)

    # Save model
    print("\n" + "=" * 60)
    print("[SAVE MODEL]")
    print("=" * 60)
    out_dir = os.path.dirname(os.path.abspath(__file__))
    model_data = {'clf': clf, 'vectorizer': vectorizer, 'labels': label_names}
    model_path = os.path.join(out_dir, 'intent_model.pkl')
    with open(model_path, 'wb') as f:
        pickle.dump(model_data, f)
    print("  [OK] intent_model.pkl")

    corpus_path = os.path.join(out_dir, 'corpus.json')
    with open(corpus_path, 'w', encoding='utf-8') as f:
        json.dump({k: list(v) for k, v in CORPUS.items()}, f, ensure_ascii=False, indent=2)
    print("  [OK] corpus.json")

    # Demo predictions
    print("\n" + "=" * 60)
    print("[DEMO] Predictions")
    print("=" * 60)
    test_samples = [
        "广州有哪些非遗项目",
        "有什么课程可以学习",
        "广州周末怎么玩",
        "苏绣传承人有哪些",
        "非遗是什么",
        "你好",
        "想买非遗周边",
        "广彩的特点是什么",
        "广州近期有什么展览",
        "广州一日游怎么安排",
    ]
    print("\n%-25s %-22s %s" % ("Input", "Predicted", "Confidence"))
    print("-" * 65)
    for text in test_samples:
        proc = preprocess(text)
        vec_s = vectorizer.transform([proc])
        pred = clf.predict(vec_s)[0]
        proba = clf.predict_proba(vec_s)[0]
        idx = list(clf.classes_).index(pred)
        conf = proba[idx]
        print("%-25s %-22s %.4f" % (text, pred, conf))

    # Ablation: training size
    print("\n" + "=" * 60)
    print("[ABLATION] Training Size vs Performance")
    print("=" * 60)
    for train_ratio in [0.5, 0.6, 0.7, 0.8, 0.9]:
        X_tr, X_te, y_tr, y_te = train_test_split(
            texts, labels, test_size=1-train_ratio, random_state=42, stratify=labels
        )
        vec = TfidfVectorizer(max_features=800, ngram_range=(1, 2), sublinear_tf=True)
        X_tr_v = vec.fit_transform(X_tr)
        X_te_v = vec.transform(X_te)
        c = SVC(kernel='linear', C=1.0, random_state=42)
        c.fit(X_tr_v, y_tr)
        p = c.predict(X_te_v)
        f = f1_score(y_te, p, average='weighted')
        print("  Train ratio %.0f%% (%3d samples): F1 = %.4f" % (
            train_ratio*100, len(X_tr), f))

    print("\n[DONE] Training complete!")
    return model_data


if __name__ == '__main__':
    main()
