(function(origin){
  if(location.origin!==origin || !document.head || document.getElementById('vista-hide-new')) return;
  const style=document.createElement('style');
  style.id='vista-hide-new';
  style.textContent="article [data-slot=\"memo-header-meta\"] + .shrink-0:not([data-sync-state]) { display: none !important; }";
  document.head.appendChild(style);
})