/** 같은 이름끼리 묶는다. 처음 나온 차례를 지킨다. Map.groupBy는 2024년 이전 아이폰에 없어 쓰지 않는다 */
export function groupBy<Item>(items: readonly Item[], nameOf: (item: Item) => string): [string, Item[]][] {
  const groups = new Map<string, Item[]>();
  for (const item of items) {
    const name = nameOf(item);
    const group = groups.get(name);
    if (group) {
      group.push(item);
    } else {
      groups.set(name, [item]);
    }
  }
  return [...groups];
}
