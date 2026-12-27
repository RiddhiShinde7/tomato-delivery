/** @param portal shown after the name, such as "Kitchen" */
export function Logo({ portal }) {
  return (
    <span className="logo">
      <img src="/favicon.svg" alt="" width="30" height="30" />
      <span>
        Tomato {portal && <span className="logo__portal">{portal}</span>}
      </span>
    </span>
  );
}
