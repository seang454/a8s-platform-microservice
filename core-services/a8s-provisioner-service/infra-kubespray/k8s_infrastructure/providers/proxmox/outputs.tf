output "nodes" {
  description = "Standardized A8S node list for On-Premise Proxmox VE Data Center nodes."
  value = [
    for name, spec in local.all_specs : {
      name          = spec.name
      instance_name = spec.instance_name
      role          = spec.role
      cloud         = "proxmox"
      zone          = var.region_code
      machine_type  = spec.machine_type
      public_ip     = local.behind_nat ? null : try(proxmox_virtual_environment_vm.node[name].ipv4_addresses[1][0], proxmox_virtual_environment_vm.node[name].ipv4_addresses[0][0], null)
      private_ip    = try(proxmox_virtual_environment_vm.node[name].ipv4_addresses[1][0], proxmox_virtual_environment_vm.node[name].ipv4_addresses[0][0], "")
      behind_nat    = local.behind_nat
      ssh_user      = var.ssh_user
    }
  ]
}
