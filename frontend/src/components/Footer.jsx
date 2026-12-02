export default function Footer() {
  return (
    <footer className="footer">
      <div className="container footer-inner">
        <span>© {new Date().getFullYear()} FlySmart Airways &amp; Reservations.</span>
        <span>Built with Java 21, Spring Boot 3, MySQL &amp; React + Vite</span>
      </div>
    </footer>
  );
}
