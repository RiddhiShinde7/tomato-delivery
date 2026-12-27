import { Send } from 'lucide-react';
import { useState } from 'react';
import { ErrorNote } from '../../components/ErrorNote';
import { useAction } from '../../lib/useAction';
import { useSession } from '../../session/SessionContext';

function suggestionsFor(order) {
  if (order.status === 'CANCELLED') return ['Who cancelled my order?', 'When do I get my money back?'];
  if (order.status === 'DELIVERED') return ['Was it late?', 'Can I get a refund?'];
  return ['Where is my order?', 'Why is it late?'];
}

export function SupportChat({ order }) {
  const { api } = useSession();
  const [messages, setMessages] = useState([]);
  const [draft, setDraft] = useState('');

  const add = (from, text) => setMessages((all) => [...all, { from, text }]);
  const ask = useAction(async (question) => {
    add('customer', question);
    setDraft('');
    const reply = await api('/api/support/ask', { method: 'POST', body: { order_id: order.id, question } });
    add('support', reply.answer);
  });

  function submit(event) {
    event.preventDefault();
    if (draft.trim()) ask.run(draft.trim());
  }

  return (
    <section className="card chat">
      <h2>Ask about this order</h2>
      <div className="chat__messages" aria-live="polite">
        {messages.map(({ from, text }, index) => (
          <p key={index} className={`bubble bubble--${from}`}>{text}</p>
        ))}
        {ask.busy && <p className="bubble bubble--support muted">Checking your order…</p>}
      </div>
      <div className="chat__suggestions">
        {suggestionsFor(order).map((question) => (
          <button key={question} className="chip" disabled={ask.busy} onClick={() => ask.run(question)}>
            {question}
          </button>
        ))}
      </div>
      <ErrorNote message={ask.error} />
      <form className="chat__form" onSubmit={submit}>
        <input
          aria-label="Your question"
          placeholder="Type a question"
          maxLength={1000}
          value={draft}
          onChange={(event) => setDraft(event.target.value)}
        />
        <button className="button button--icon" aria-label="Send" disabled={ask.busy || !draft.trim()}>
          <Send size={18} />
        </button>
      </form>
    </section>
  );
}
