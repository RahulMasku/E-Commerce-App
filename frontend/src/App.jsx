import { useEffect, useState } from 'react';
import axiosClient from './api/axiosClient';

function App() {
  const [health, setHealth] = useState(null);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    axiosClient
      .get('/health')
      .then((res) => {
        setHealth(res.data);
        setError(null);
      })
      .catch((err) => {
        setError(err.message || 'Failed to connect to backend');
      })
      .finally(() => {
        setLoading(false);
      });
  }, []);

  return (
    <main className="app-shell">
      <h1>E-Commerce Application</h1>
      <p className="subtitle">
        Initial project skeleton is running. Business features will be added next.
      </p>

      <section className="status-card">
        <h2>System Connectivity</h2>
        {loading && <p>Checking backend and database connection...</p>}
        {error && <p className="status-error">Backend connection error: {error}</p>}
        {health && (
          <ul className="status-list">
            <li>
              <strong>Backend Status:</strong> {health.status} ({health.service})
            </li>
            <li>
              <strong>MySQL Database:</strong> {health.database}
            </li>
            <li>
              <strong>Checked At:</strong> {health.timestamp}
            </li>
          </ul>
        )}
      </section>
    </main>
  );
}

export default App;
