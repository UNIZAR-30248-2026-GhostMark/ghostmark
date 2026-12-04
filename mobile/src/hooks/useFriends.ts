import { useEffect, useState } from "react";

import { getMyFriends, type Friend } from "../api/friends";

type Status = "loading" | "loaded" | "error";

export function useFriends() {
  const [friends, setFriends] = useState<Friend[]>([]);
  const [status, setStatus] = useState<Status>("loading");
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let active = true;
    void getMyFriends().then((items) => {
      if (!active) return;
      setFriends(items);
      setStatus("loaded");
    }).catch(() => {
      if (active) setStatus("error");
    });
    return () => { active = false; };
  }, [attempt]);

  function reload() {
    setStatus("loading");
    setAttempt((value) => value + 1);
  }

  return { friends, setFriends, status, reload };
}
