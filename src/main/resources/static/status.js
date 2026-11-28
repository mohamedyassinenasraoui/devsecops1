async function checkHealth() {
  const label = document.getElementById('health');
  try {
    const response = await fetch('/actuator/health', {cache: 'no-store'});
    label.textContent = response.ok ? (await response.json()).status : 'Unavailable';
  } catch {
    label.textContent = 'Unavailable';
  }
}
checkHealth();
setInterval(checkHealth, 30000);
