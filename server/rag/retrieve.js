import { tokenizeQuery } from './tokenizer.js';
import { getGuidesByIds } from './store.js';

export function retrieveGuides(bm25Index, queryText, { topK = 3, maxSnippetLength = 500 } = {}) {
  if (!queryText || bm25Index.docCount === 0) return [];

  const tokens = tokenizeQuery(queryText);
  if (tokens.length === 0) return [];

  const results = bm25Index.search(tokens, { topK: topK * 2 });
  if (!results.length) return [];

  const guides = getGuidesByIds(results.map(r => r.docId));

  const formatted = [];
  for (let i = 0; i < results.length; i += 1) {
    const guide = guides[i];
    if (!guide || guide.deleted) continue;

    formatted.push({
      id: results[i].docId,
      score: results[i].score,
      city: guide.city,
      guideType: guide.guide_type,
      snippet: matchedSnippet(
        guide.source_text,
        tokens,
        bm25Index,
        results[i].docId,
        maxSnippetLength
      )
    });
    if (formatted.length >= topK) break;
  }

  return formatted;
}

function matchedSnippet(source, tokens, index, docId, length) {
  const normalized = source.toLowerCase();
  const matches = tokens
    .filter(token => index.invertedIndex.get(token)?.has(docId))
    .sort((a, b) => index.invertedIndex.get(a).size - index.invertedIndex.get(b).size);
  const anchor = matches.map(token => normalized.indexOf(token)).find(offset => offset >= 0);
  const start =
    anchor === undefined
      ? 0
      : Math.max(0, Math.min(anchor - Math.floor(length / 3), source.length - length));
  return source.substring(start, start + length);
}

export function formatRetrievedContext(results) {
  if (!results.length) return '';

  const sections = results.map((r, i) => {
    const city = r.city || '未知';
    const type = r.guideType || '未知';
    return `【参考攻略${i + 1}】城市:${city} 类型:${type}\n${r.snippet}`;
  });

  const header =
    '## 参考攻略（系统检索）\n' +
    '以下内容来自系统检索到的相似攻略，仅供辅助提取参考，请勿直接复制其中的地点到结果中：\n\n';

  return header + sections.join('\n---\n') + '\n';
}
