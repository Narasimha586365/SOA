export default function Footer() {
  return (
    <footer className="footer">
      <div className="container footer-inner">
        <div>
          <div className="footer-brand">
            <span className="brand-mark">DB</span>
            <span>
              Demand<strong>Bite</strong>
            </span>
          </div>
        </div>

        <div className="footer-arch">
          <h4>Demo accounts</h4>
          <ul>
            <li>demo@demandbite.com / Demo@123</li>
            <li>admin@demandbite.com / Admin@123</li>
          </ul>
        </div>
      </div>
      <div className="footer-bottom">DemandBite - academic project, no real payments are processed.</div>
    </footer>
  );
}
