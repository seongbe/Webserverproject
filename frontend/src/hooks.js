import { useCallback, useEffect, useState } from 'react';

/** 화면 진입 시 데이터를 불러오는 공통 훅 */
export function useFetch(fetcher, deps) {
  const [data, setData] = useState(null);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(true);

  // eslint-disable-next-line react-hooks/exhaustive-deps
  const load = useCallback(fetcher, deps);

  const run = useCallback(() => {
    setLoading(true);
    setError(null);
    return load()
      .then(setData)
      .catch(setError)
      .finally(() => setLoading(false));
  }, [load]);

  useEffect(() => {
    run();
  }, [run]);

  return { data, error, loading, reload: run, setData };
}
